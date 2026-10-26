package br.com.loja.service;

import br.com.loja.dto.ComponenteRequisicao;
import br.com.loja.dto.PecaRequisicao;
import br.com.loja.dto.ProdutoAdminResposta;
import br.com.loja.model.Componente;
import br.com.loja.model.Peca;
import br.com.loja.model.Produto;
import br.com.loja.model.Variante;
import br.com.loja.repository.ProdutoRepository;
import br.com.loja.service.excecao.RecursoNaoEncontradoException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Do que o produto é feito: peças impressas e componentes comprados prontos. Toda operação devolve
 * o produto atualizado, com custo recalculado e avisos (ex.: peça maior que a impressora).
 */
@Service
public class ComposicaoProdutoService {

    private final ProdutoService produtoService;
    private final ProdutoRepository produtoRepository;
    private final ProdutoMapeador mapeador;

    public ComposicaoProdutoService(ProdutoService produtoService, ProdutoRepository produtoRepository,
                                    ProdutoMapeador mapeador) {
        this.produtoService = produtoService;
        this.produtoRepository = produtoRepository;
        this.mapeador = mapeador;
    }

    // ----- Peças -----

    /** Peça nova fica sem filamento nas variantes existentes até que ele seja definido (gera aviso). */
    @Transactional
    public ProdutoAdminResposta adicionarPeca(Long produtoId, PecaRequisicao r) {
        Produto produto = produtoService.buscarEntidade(produtoId);
        produto.adicionarPeca(new Peca(produto, r.nome().trim(), r.quantidade(), r.tempoImpressaoMin(), r.gramas(),
                r.larguraMm(), r.profundidadeMm(), r.alturaMm()));
        return salvar(produto);
    }

    @Transactional
    public ProdutoAdminResposta atualizarPeca(Long produtoId, Long pecaId, PecaRequisicao r) {
        Produto produto = produtoService.buscarEntidade(produtoId);
        buscarPeca(produto, pecaId).atualizar(r.nome().trim(), r.quantidade(), r.tempoImpressaoMin(), r.gramas(),
                r.larguraMm(), r.profundidadeMm(), r.alturaMm());
        return salvar(produto);
    }

    @Transactional
    public ProdutoAdminResposta removerPeca(Long produtoId, Long pecaId) {
        Produto produto = produtoService.buscarEntidade(produtoId);
        Peca peca = buscarPeca(produto, pecaId);
        // Primeiro apaga os vínculos peça-filamento das variantes, e só depois a peça: assim a
        // ordem dos DELETEs no banco fica garantida.
        for (Variante variante : produto.getVariantes()) {
            variante.removerFilamentoDa(peca);
        }
        produtoRepository.flush();
        produto.removerPeca(peca);
        return salvar(produto);
    }

    // ----- Componentes -----

    @Transactional
    public ProdutoAdminResposta adicionarComponente(Long produtoId, ComponenteRequisicao r) {
        Produto produto = produtoService.buscarEntidade(produtoId);
        produto.adicionarComponente(new Componente(produto, r.nome().trim(), r.quantidade(), r.custoUnitario()));
        return salvar(produto);
    }

    @Transactional
    public ProdutoAdminResposta atualizarComponente(Long produtoId, Long componenteId, ComponenteRequisicao r) {
        Produto produto = produtoService.buscarEntidade(produtoId);
        buscarComponente(produto, componenteId).atualizar(r.nome().trim(), r.quantidade(), r.custoUnitario());
        return salvar(produto);
    }

    @Transactional
    public ProdutoAdminResposta removerComponente(Long produtoId, Long componenteId) {
        Produto produto = produtoService.buscarEntidade(produtoId);
        produto.removerComponente(buscarComponente(produto, componenteId));
        return salvar(produto);
    }

    // ----- Apoio -----

    private ProdutoAdminResposta salvar(Produto produto) {
        produto.marcarAtualizado();
        produtoRepository.flush(); // grava agora para a resposta já trazer os IDs novos
        return mapeador.paraAdmin(produto);
    }

    static Peca buscarPeca(Produto produto, Long pecaId) {
        return produto.getPecas().stream()
                .filter(p -> p.getId().equals(pecaId))
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Peça " + pecaId + " não encontrada no produto " + produto.getId() + "."));
    }

    private static Componente buscarComponente(Produto produto, Long componenteId) {
        return produto.getComponentes().stream()
                .filter(c -> c.getId().equals(componenteId))
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Componente " + componenteId + " não encontrado no produto " + produto.getId() + "."));
    }
}
