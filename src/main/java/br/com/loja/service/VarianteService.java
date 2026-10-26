package br.com.loja.service;

import br.com.loja.dto.ProdutoAdminResposta;
import br.com.loja.dto.VarianteRequisicao;
import br.com.loja.model.Filamento;
import br.com.loja.model.Peca;
import br.com.loja.model.Produto;
import br.com.loja.model.StatusProduto;
import br.com.loja.model.Variante;
import br.com.loja.repository.ProdutoRepository;
import br.com.loja.repository.VarianteRepository;
import br.com.loja.service.excecao.ConflitoException;
import br.com.loja.service.excecao.RecursoNaoEncontradoException;
import br.com.loja.service.excecao.RegraDeNegocioException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Variantes de cor. Regras:
 * <ul>
 *   <li>de 1 a 3 por produto (o mínimo é cobrado na publicação);</li>
 *   <li>SKU único na loja toda; nome único dentro do produto;</li>
 *   <li>ao criar ou editar, cada peça do produto precisa ter exatamente um filamento.</li>
 * </ul>
 */
@Service
public class VarianteService {

    private final ProdutoService produtoService;
    private final ProdutoRepository produtoRepository;
    private final VarianteRepository varianteRepository;
    private final FilamentoService filamentoService;
    private final ProdutoMapeador mapeador;

    public VarianteService(ProdutoService produtoService, ProdutoRepository produtoRepository,
                           VarianteRepository varianteRepository, FilamentoService filamentoService,
                           ProdutoMapeador mapeador) {
        this.produtoService = produtoService;
        this.produtoRepository = produtoRepository;
        this.varianteRepository = varianteRepository;
        this.filamentoService = filamentoService;
        this.mapeador = mapeador;
    }

    @Transactional
    public ProdutoAdminResposta criar(Long produtoId, VarianteRequisicao r) {
        Produto produto = produtoService.buscarEntidade(produtoId);
        if (produto.getVariantes().size() >= Produto.MAXIMO_VARIANTES) {
            throw new RegraDeNegocioException("Cada produto pode ter no máximo " + Produto.MAXIMO_VARIANTES
                    + " variantes de cor.");
        }
        String sku = r.sku().trim();
        if (varianteRepository.existsBySku(sku)) {
            throw new ConflitoException("Já existe uma variante com o SKU \"" + sku + "\".");
        }
        String nome = r.nome().trim();
        verificarNomeUnico(produto, nome, null);

        Map<Peca, Filamento> filamentos = resolverFilamentos(produto, r.filamentos());
        Variante variante = new Variante(produto, nome, sku);
        filamentos.forEach(variante::definirFilamento);
        produto.adicionarVariante(variante);
        return salvar(produto);
    }

    @Transactional
    public ProdutoAdminResposta atualizar(Long produtoId, Long varianteId, VarianteRequisicao r) {
        Produto produto = produtoService.buscarEntidade(produtoId);
        Variante variante = buscarVariante(produto, varianteId);

        String sku = r.sku().trim();
        if (varianteRepository.existsBySkuAndIdNot(sku, varianteId)) {
            throw new ConflitoException("Já existe uma variante com o SKU \"" + sku + "\".");
        }
        String nome = r.nome().trim();
        verificarNomeUnico(produto, nome, varianteId);

        Map<Peca, Filamento> filamentos = resolverFilamentos(produto, r.filamentos());
        variante.setNome(nome);
        variante.setSku(sku);
        filamentos.forEach(variante::definirFilamento);
        variante.manterSomenteFilamentosDe(filamentos.keySet());
        return salvar(produto);
    }

    @Transactional
    public ProdutoAdminResposta excluir(Long produtoId, Long varianteId) {
        Produto produto = produtoService.buscarEntidade(produtoId);
        Variante variante = buscarVariante(produto, varianteId);
        if (produto.getStatus() == StatusProduto.PUBLICADO && produto.getVariantes().size() == 1) {
            throw new RegraDeNegocioException(
                    "Não é possível excluir a única variante de um produto publicado. Despublique antes.");
        }
        produto.removerVariante(variante);
        return salvar(produto);
    }

    Variante buscarEntidade(Long varianteId) {
        return varianteRepository.findById(varianteId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Variante " + varianteId + " não encontrada."));
    }

    /** Confere que a lista cobre cada peça do produto exatamente uma vez, com filamentos existentes. */
    private Map<Peca, Filamento> resolverFilamentos(Produto produto, List<VarianteRequisicao.FilamentoDaPeca> itens) {
        List<VarianteRequisicao.FilamentoDaPeca> lista = itens == null ? List.of() : itens;
        Map<Peca, Filamento> resultado = new LinkedHashMap<>();
        Set<Long> pecasVistas = new HashSet<>();
        for (VarianteRequisicao.FilamentoDaPeca item : lista) {
            if (!pecasVistas.add(item.pecaId())) {
                throw new RegraDeNegocioException("A peça " + item.pecaId() + " foi informada mais de uma vez.");
            }
            Peca peca = produto.getPecas().stream()
                    .filter(p -> p.getId().equals(item.pecaId()))
                    .findFirst()
                    .orElseThrow(() -> new RegraDeNegocioException(
                            "A peça " + item.pecaId() + " não pertence a este produto."));
            resultado.put(peca, filamentoService.buscarEntidade(item.filamentoId()));
        }
        List<String> faltando = produto.getPecas().stream()
                .filter(p -> !pecasVistas.contains(p.getId()))
                .map(Peca::getNome)
                .toList();
        if (!faltando.isEmpty()) {
            throw new RegraDeNegocioException("Informe o filamento de todas as peças. Faltando: "
                    + String.join(", ", faltando) + ".");
        }
        return resultado;
    }

    private static void verificarNomeUnico(Produto produto, String nome, Long ignorarId) {
        boolean repetido = produto.getVariantes().stream()
                .anyMatch(v -> v.getNome().equalsIgnoreCase(nome) && !v.getId().equals(ignorarId));
        if (repetido) {
            throw new ConflitoException("O produto já tem uma variante chamada \"" + nome + "\".");
        }
    }

    private static Variante buscarVariante(Produto produto, Long varianteId) {
        return produto.getVariantes().stream()
                .filter(v -> v.getId().equals(varianteId))
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Variante " + varianteId + " não encontrada no produto " + produto.getId() + "."));
    }

    private ProdutoAdminResposta salvar(Produto produto) {
        produto.marcarAtualizado();
        produtoRepository.flush();
        return mapeador.paraAdmin(produto);
    }
}
