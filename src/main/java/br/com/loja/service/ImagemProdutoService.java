package br.com.loja.service;

import br.com.loja.armazenamento.ArmazenamentoImagens;
import br.com.loja.armazenamento.ImagensProperties;
import br.com.loja.dto.ProdutoAdminResposta;
import br.com.loja.model.ImagemProduto;
import br.com.loja.model.Produto;
import br.com.loja.repository.ProdutoRepository;
import br.com.loja.service.excecao.ImagemMuitoGrandeException;
import br.com.loja.service.excecao.RecursoNaoEncontradoException;
import br.com.loja.service.excecao.RegraDeNegocioException;
import br.com.loja.service.excecao.TipoImagemNaoSuportadoException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Imagens de um produto. Regras:
 * <ul>
 *   <li>só JPEG, PNG ou WEBP (conferido pelo conteúdo do arquivo), até o tamanho máximo configurado;</li>
 *   <li>a primeira imagem enviada vira a principal; removendo a principal, a próxima da ordem assume;</li>
 *   <li>sempre existe exatamente uma principal enquanto houver imagens (garantido também por índice no banco).</li>
 * </ul>
 */
@Service
public class ImagemProdutoService {

    private static final Comparator<ImagemProduto> ORDEM_EXIBICAO =
            Comparator.comparingInt(ImagemProduto::getOrdem).thenComparing(ImagemProduto::getId);

    private final ProdutoService produtoService;
    private final ProdutoRepository produtoRepository;
    private final ProdutoMapeador mapeador;
    private final ArmazenamentoImagens armazenamento;
    private final ImagensProperties propriedades;

    public ImagemProdutoService(ProdutoService produtoService, ProdutoRepository produtoRepository,
                                ProdutoMapeador mapeador, ArmazenamentoImagens armazenamento,
                                ImagensProperties propriedades) {
        this.produtoService = produtoService;
        this.produtoRepository = produtoRepository;
        this.mapeador = mapeador;
        this.armazenamento = armazenamento;
        this.propriedades = propriedades;
    }

    @Transactional
    public ProdutoAdminResposta adicionar(Long produtoId, MultipartFile arquivo) {
        Produto produto = produtoService.buscarEntidade(produtoId);

        if (arquivo == null || arquivo.isEmpty()) {
            throw new RegraDeNegocioException("Envie um arquivo de imagem no campo \"arquivo\".");
        }
        if (arquivo.getSize() > propriedades.tamanhoMaximo().toBytes()) {
            throw new ImagemMuitoGrandeException("A imagem deve ter no máximo " + propriedades.tamanhoMaximo() + ".");
        }
        if (produto.getImagens().size() >= propriedades.maxPorProduto()) {
            throw new RegraDeNegocioException(
                    "O produto já tem o máximo de " + propriedades.maxPorProduto() + " imagens.");
        }

        byte[] conteudo = lerConteudo(arquivo);
        TipoImagem tipo = TipoImagem.detectar(conteudo).orElseThrow(() ->
                new TipoImagemNaoSuportadoException("Formato de imagem não suportado. Envie JPEG, PNG ou WEBP."));

        // Nome gerado pelo sistema (UUID): ignora o nome original, que pode conter caracteres perigosos.
        String chave = "produtos/" + produto.getId() + "/" + UUID.randomUUID() + "." + tipo.getExtensao();
        int proximaOrdem = produto.getImagens().stream().mapToInt(ImagemProduto::getOrdem).max().orElse(-1) + 1;
        boolean principal = produto.getImagemPrincipal().isEmpty();

        armazenamento.salvar(chave, new ByteArrayInputStream(conteudo));
        Transacoes.seForDesfeita(() -> armazenamento.remover(chave));

        produto.adicionarImagem(new ImagemProduto(produto, chave, tipo.getTipoConteudo(), conteudo.length,
                proximaOrdem, principal));
        produto.marcarAtualizado();
        produtoRepository.flush(); // grava agora para a resposta já trazer o ID da imagem
        return mapeador.paraAdmin(produto);
    }

    @Transactional
    public ProdutoAdminResposta remover(Long produtoId, Long imagemId) {
        Produto produto = produtoService.buscarEntidade(produtoId);
        ImagemProduto imagem = buscarImagem(produto, imagemId);

        produto.removerImagem(imagem);
        // Grava a remoção antes de promover outra imagem a principal, senão o índice único
        // parcial do banco veria duas principais ao mesmo tempo.
        produtoRepository.flush();

        List<ImagemProduto> restantes = ordenadas(produto);
        for (int i = 0; i < restantes.size(); i++) {
            restantes.get(i).setOrdem(i);
        }
        if (imagem.isPrincipal() && !restantes.isEmpty()) {
            restantes.getFirst().setPrincipal(true);
        }
        produto.marcarAtualizado();

        Transacoes.aposCommit(() -> armazenamento.remover(imagem.getChave()));
        produtoRepository.flush();
        return mapeador.paraAdmin(produto);
    }

    @Transactional
    public ProdutoAdminResposta definirPrincipal(Long produtoId, Long imagemId) {
        Produto produto = produtoService.buscarEntidade(produtoId);
        ImagemProduto nova = buscarImagem(produto, imagemId);

        produto.getImagemPrincipal().ifPresent(atual -> atual.setPrincipal(false));
        produtoRepository.flush(); // desmarca a antiga antes de marcar a nova (índice único parcial)
        nova.setPrincipal(true);
        produto.marcarAtualizado();

        produtoRepository.flush();
        return mapeador.paraAdmin(produto);
    }

    @Transactional
    public ProdutoAdminResposta reordenar(Long produtoId, List<Long> imagemIds) {
        Produto produto = produtoService.buscarEntidade(produtoId);

        Set<Long> idsAtuais = new HashSet<>();
        produto.getImagens().forEach(img -> idsAtuais.add(img.getId()));
        if (imagemIds.size() != idsAtuais.size() || !idsAtuais.equals(new HashSet<>(imagemIds))) {
            throw new RegraDeNegocioException("Informe os IDs de todas as imagens do produto, cada um uma única vez.");
        }

        for (int i = 0; i < imagemIds.size(); i++) {
            buscarImagem(produto, imagemIds.get(i)).setOrdem(i);
        }
        produto.marcarAtualizado();

        produtoRepository.flush();
        return mapeador.paraAdmin(produto);
    }

    private static ImagemProduto buscarImagem(Produto produto, Long imagemId) {
        return produto.getImagens().stream()
                .filter(img -> img.getId().equals(imagemId))
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Imagem " + imagemId + " não encontrada no produto " + produto.getId() + "."));
    }

    private static List<ImagemProduto> ordenadas(Produto produto) {
        return produto.getImagens().stream().sorted(ORDEM_EXIBICAO).toList();
    }

    private static byte[] lerConteudo(MultipartFile arquivo) {
        try {
            return arquivo.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Falha ao ler o arquivo enviado", e);
        }
    }
}
