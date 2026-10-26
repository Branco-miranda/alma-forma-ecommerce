package br.com.loja.controller;

import br.com.loja.dto.ComponenteRequisicao;
import br.com.loja.dto.PecaRequisicao;
import br.com.loja.dto.ProdutoAdminResposta;
import br.com.loja.dto.VarianteRequisicao;
import br.com.loja.service.ComposicaoProdutoService;
import br.com.loja.service.VarianteService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Peças, componentes e variantes de um produto (exige login: está sob /api/admin/**).
 * Toda operação devolve o produto completo, com custo por variante recalculado e avisos.
 */
@RestController
@RequestMapping("/api/admin/produtos/{produtoId}")
public class ProdutoComposicaoController {

    private final ComposicaoProdutoService composicaoService;
    private final VarianteService varianteService;

    public ProdutoComposicaoController(ComposicaoProdutoService composicaoService, VarianteService varianteService) {
        this.composicaoService = composicaoService;
        this.varianteService = varianteService;
    }

    // ----- Peças -----

    @PostMapping("/pecas")
    @ResponseStatus(HttpStatus.CREATED)
    public ProdutoAdminResposta adicionarPeca(@PathVariable Long produtoId, @Valid @RequestBody PecaRequisicao r) {
        return composicaoService.adicionarPeca(produtoId, r);
    }

    @PutMapping("/pecas/{pecaId}")
    public ProdutoAdminResposta atualizarPeca(@PathVariable Long produtoId, @PathVariable Long pecaId,
                                              @Valid @RequestBody PecaRequisicao r) {
        return composicaoService.atualizarPeca(produtoId, pecaId, r);
    }

    @DeleteMapping("/pecas/{pecaId}")
    public ProdutoAdminResposta removerPeca(@PathVariable Long produtoId, @PathVariable Long pecaId) {
        return composicaoService.removerPeca(produtoId, pecaId);
    }

    // ----- Componentes comprados -----

    @PostMapping("/componentes")
    @ResponseStatus(HttpStatus.CREATED)
    public ProdutoAdminResposta adicionarComponente(@PathVariable Long produtoId,
                                                    @Valid @RequestBody ComponenteRequisicao r) {
        return composicaoService.adicionarComponente(produtoId, r);
    }

    @PutMapping("/componentes/{componenteId}")
    public ProdutoAdminResposta atualizarComponente(@PathVariable Long produtoId, @PathVariable Long componenteId,
                                                    @Valid @RequestBody ComponenteRequisicao r) {
        return composicaoService.atualizarComponente(produtoId, componenteId, r);
    }

    @DeleteMapping("/componentes/{componenteId}")
    public ProdutoAdminResposta removerComponente(@PathVariable Long produtoId, @PathVariable Long componenteId) {
        return composicaoService.removerComponente(produtoId, componenteId);
    }

    // ----- Variantes de cor -----

    @PostMapping("/variantes")
    @ResponseStatus(HttpStatus.CREATED)
    public ProdutoAdminResposta criarVariante(@PathVariable Long produtoId, @Valid @RequestBody VarianteRequisicao r) {
        return varianteService.criar(produtoId, r);
    }

    @PutMapping("/variantes/{varianteId}")
    public ProdutoAdminResposta atualizarVariante(@PathVariable Long produtoId, @PathVariable Long varianteId,
                                                  @Valid @RequestBody VarianteRequisicao r) {
        return varianteService.atualizar(produtoId, varianteId, r);
    }

    @DeleteMapping("/variantes/{varianteId}")
    public ProdutoAdminResposta excluirVariante(@PathVariable Long produtoId, @PathVariable Long varianteId) {
        return varianteService.excluir(produtoId, varianteId);
    }
}
