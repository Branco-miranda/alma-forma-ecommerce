package br.com.loja.service;

import br.com.loja.armazenamento.ArmazenamentoImagens;
import br.com.loja.dto.PaginaResposta;
import br.com.loja.dto.PrecosCanalRequisicao;
import br.com.loja.dto.ProdutoAdminResposta;
import br.com.loja.dto.ProdutoPublicoResposta;
import br.com.loja.dto.ProdutoRequisicao;
import br.com.loja.dto.ProdutoResumoPublicoResposta;
import br.com.loja.model.Canal;
import br.com.loja.model.Disponibilidade;
import br.com.loja.model.ImagemProduto;
import br.com.loja.model.OrigemModelo;
import br.com.loja.model.Produto;
import br.com.loja.model.StatusProduto;
import br.com.loja.repository.ProdutoRepository;
import br.com.loja.service.excecao.CampoInvalidoException;
import br.com.loja.service.excecao.ConflitoException;
import br.com.loja.service.excecao.RecursoNaoEncontradoException;
import br.com.loja.service.excecao.RegraDeNegocioException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class ProdutoService {

    static final int TAMANHO_PAGINA_MAXIMO = 100;
    private static final int TAMANHO_MAXIMO_SLUG_BASE = 180;

    private final ProdutoRepository repository;
    private final ProdutoMapeador mapeador;
    private final ArmazenamentoImagens armazenamento;

    public ProdutoService(ProdutoRepository repository, ProdutoMapeador mapeador, ArmazenamentoImagens armazenamento) {
        this.repository = repository;
        this.mapeador = mapeador;
        this.armazenamento = armazenamento;
    }

    // ===================== Admin =====================

    @Transactional
    public ProdutoAdminResposta criar(ProdutoRequisicao requisicao) {
        String slugInformado = limpar(requisicao.slug());
        String slug;
        if (slugInformado != null) {
            if (repository.existsBySlug(slugInformado)) {
                throw new ConflitoException("Já existe um produto com o slug \"" + slugInformado + "\".");
            }
            slug = slugInformado;
        } else {
            slug = gerarSlugUnico(requisicao.nome());
        }

        Produto produto = new Produto(requisicao.nome().trim(), slug);
        aplicarDados(produto, requisicao);
        return mapeador.paraAdmin(repository.save(produto));
    }

    /** @param busca opcional: procura no nome, slug e SKU das variantes, sem diferenciar maiúsculas */
    @Transactional(readOnly = true)
    public PaginaResposta<ProdutoAdminResposta> listarAdmin(StatusProduto status, String busca, int pagina, int tamanho) {
        Pageable pageable = paginacao(pagina, tamanho);
        String termo = limpar(busca);
        Page<Produto> produtos;
        if (termo == null) {
            produtos = status == null ? repository.findAll(pageable) : repository.findByStatus(status, pageable);
        } else {
            String padrao = "%" + escaparLike(termo.toLowerCase(Locale.ROOT)) + "%";
            produtos = status == null ? repository.buscar(padrao, pageable)
                    : repository.buscarPorStatus(status, padrao, pageable);
        }
        return PaginaResposta.de(produtos.map(mapeador::paraAdmin));
    }

    /** "%" e "_" digitados na busca são procurados literalmente, e não como curingas do LIKE. */
    private static String escaparLike(String texto) {
        return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    @Transactional(readOnly = true)
    public ProdutoAdminResposta buscarAdmin(Long id) {
        return mapeador.paraAdmin(buscarEntidade(id));
    }

    @Transactional
    public ProdutoAdminResposta atualizar(Long id, ProdutoRequisicao requisicao) {
        Produto produto = buscarEntidade(id);

        String novoSlug = limpar(requisicao.slug());
        if (novoSlug != null && !novoSlug.equals(produto.getSlug())) {
            if (repository.existsBySlugAndIdNot(novoSlug, id)) {
                throw new ConflitoException("Já existe um produto com o slug \"" + novoSlug + "\".");
            }
            produto.setSlug(novoSlug);
        }

        produto.setNome(requisicao.nome().trim());
        aplicarDados(produto, requisicao);
        produto.marcarAtualizado();
        return mapeador.paraAdmin(produto);
    }

    @Transactional
    public void excluir(Long id) {
        Produto produto = buscarEntidade(id);
        List<String> chaves = produto.getImagens().stream().map(ImagemProduto::getChave).toList();
        repository.excluirPorId(id);
        // Os arquivos só são apagados se a exclusão no banco for confirmada.
        Transacoes.aposCommit(() -> chaves.forEach(armazenamento::remover));
    }

    /** Publicar exige ao menos uma variante de cor (o produto é vendido em 1 a 3 variantes). */
    @Transactional
    public ProdutoAdminResposta alterarStatus(Long id, StatusProduto status) {
        Produto produto = buscarEntidade(id);
        if (status == StatusProduto.PUBLICADO && produto.getVariantes().isEmpty()) {
            throw new RegraDeNegocioException("Cadastre ao menos uma variante de cor antes de publicar.");
        }
        produto.setStatus(status);
        produto.marcarAtualizado();
        return mapeador.paraAdmin(produto);
    }

    /**
     * Preços nos marketplaces. Substitui todos: canal fora da lista ou com preço vazio volta ao sugerido.
     * O preço do site não entra aqui: é o preço de venda (aba Dados).
     */
    @Transactional
    public ProdutoAdminResposta definirPrecosCanal(Long id, PrecosCanalRequisicao requisicao) {
        Produto produto = buscarEntidade(id);
        Map<Canal, BigDecimal> precos = new EnumMap<>(Canal.class);
        for (int i = 0; i < requisicao.precos().size(); i++) {
            PrecosCanalRequisicao.Item item = requisicao.precos().get(i);
            if (!item.canal().isMarketplace()) {
                throw new CampoInvalidoException("precos[" + i + "].canal",
                        "O preço do site é o preço de venda do produto (aba Dados).");
            }
            if (requisicao.precos().stream().limit(i).anyMatch(anterior -> anterior.canal() == item.canal())) {
                throw new CampoInvalidoException("precos[" + i + "].canal",
                        "O canal " + item.canal().getNome() + " aparece mais de uma vez.");
            }
            if (item.preco() != null) {
                precos.put(item.canal(), item.preco());
            }
        }
        produto.definirPrecosCanal(precos);
        produto.marcarAtualizado();
        return mapeador.paraAdmin(produto);
    }

    // ===================== Público (vitrine) =====================

    /**
     * Só produtos PUBLICADOS, dos mais recentes para os mais antigos.
     *
     * @param busca opcional: procura no nome (e também no slug e no SKU), sem diferenciar maiúsculas
     */
    @Transactional(readOnly = true)
    public PaginaResposta<ProdutoResumoPublicoResposta> listarPublicados(String busca, int pagina, int tamanho) {
        Pageable pageable = paginacao(pagina, tamanho);
        String termo = limpar(busca);
        Page<Produto> produtos = termo == null
                ? repository.findByStatus(StatusProduto.PUBLICADO, pageable)
                : repository.buscarPorStatus(StatusProduto.PUBLICADO, "%" + escaparLike(termo.toLowerCase(Locale.ROOT)) + "%", pageable);
        return PaginaResposta.de(produtos.map(mapeador::paraResumoPublico));
    }

    /** Rascunho responde 404, igual a um slug inexistente: o público nem sabe que ele existe. */
    @Transactional(readOnly = true)
    public ProdutoPublicoResposta buscarPublicado(String slug) {
        return repository.findBySlugAndStatus(slug, StatusProduto.PUBLICADO)
                .map(mapeador::paraPublico)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Produto não encontrado."));
    }

    // ===================== Apoio =====================

    Produto buscarEntidade(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Produto " + id + " não encontrado."));
    }

    private static void aplicarDados(Produto produto, ProdutoRequisicao requisicao) {
        Disponibilidade disponibilidade = requisicao.disponibilidade() == null
                ? Disponibilidade.EM_ESTOQUE : requisicao.disponibilidade();
        if (disponibilidade == Disponibilidade.SOB_ENCOMENDA && requisicao.prazoProducaoDias() == null) {
            throw new CampoInvalidoException("prazoProducaoDias",
                    "Informe o prazo de produção em dias para produtos sob encomenda.");
        }

        produto.setDescricao(limpar(requisicao.descricao()));
        produto.setPrecoVenda(requisicao.precoVenda());
        produto.setDisponibilidade(disponibilidade);
        produto.setPrazoProducaoDias(requisicao.prazoProducaoDias());
        produto.setObservacoesPreparo(limpar(requisicao.observacoesPreparo()));
        produto.setTempoMontagemMin(requisicao.tempoMontagemMin() == null ? 0 : requisicao.tempoMontagemMin());
        produto.setCustoEmbalagem(requisicao.custoEmbalagem() == null ? BigDecimal.ZERO : requisicao.custoEmbalagem());
        produto.setPesoEmbaladoGramas(requisicao.pesoEmbaladoGramas());
        produto.setEmbalagemComprimentoCm(requisicao.embalagemComprimentoCm());
        produto.setEmbalagemLarguraCm(requisicao.embalagemLarguraCm());
        produto.setEmbalagemAlturaCm(requisicao.embalagemAlturaCm());
        produto.setOrigemModelo(requisicao.origemModelo() == null ? OrigemModelo.PROPRIO : requisicao.origemModelo());
        produto.setTipoLicenca(limpar(requisicao.tipoLicenca()));
        produto.setLinkModelo(limpar(requisicao.linkModelo()));
        produto.setCreditoAutor(limpar(requisicao.creditoAutor()));
    }

    /** Página negativa vira 0 e o tamanho fica entre 1 e 100, para ninguém pedir a tabela inteira de uma vez. */
    private static Pageable paginacao(int pagina, int tamanho) {
        int tamanhoValido = Math.clamp(tamanho, 1, TAMANHO_PAGINA_MAXIMO);
        return PageRequest.of(Math.max(pagina, 0), tamanhoValido,
                Sort.by(Sort.Order.desc("criadoEm"), Sort.Order.desc("id")));
    }

    /** Se "vaso-canelado" já existe, tenta "vaso-canelado-2", "vaso-canelado-3"... */
    private String gerarSlugUnico(String nome) {
        String base = gerarSlug(nome);
        String slug = base;
        for (int sufixo = 2; repository.existsBySlug(slug); sufixo++) {
            slug = base + "-" + sufixo;
        }
        return slug;
    }

    /** "Vaso Canelado Pequeno!" vira "vaso-canelado-pequeno". */
    static String gerarSlug(String texto) {
        String semAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String slug = semAcentos.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-+|-+$)", "");
        if (slug.length() > TAMANHO_MAXIMO_SLUG_BASE) {
            slug = slug.substring(0, TAMANHO_MAXIMO_SLUG_BASE).replaceAll("-+$", "");
        }
        return slug.isEmpty() ? "produto" : slug;
    }

    /** Tira espaços das pontas; texto vazio vira null (campo não preenchido). */
    static String limpar(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        return texto.trim();
    }
}
