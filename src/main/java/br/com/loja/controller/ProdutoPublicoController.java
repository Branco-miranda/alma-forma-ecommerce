package br.com.loja.controller;

import br.com.loja.dto.PaginaResposta;
import br.com.loja.dto.ProdutoPublicoResposta;
import br.com.loja.dto.ProdutoResumoPublicoResposta;
import br.com.loja.service.ProdutoService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rotas da vitrine, sem login. Só mostram produtos PUBLICADOS e nunca expõem custo ou fornecedor.
 */
@RestController
@RequestMapping("/api/produtos")
public class ProdutoPublicoController {

    private final ProdutoService produtoService;

    public ProdutoPublicoController(ProdutoService produtoService) {
        this.produtoService = produtoService;
    }

    /** Ex.: GET /api/produtos?busca=vaso&pagina=0&tamanho=20 (página começa em 0; tamanho máximo 100). */
    @GetMapping
    public PaginaResposta<ProdutoResumoPublicoResposta> listar(@RequestParam(required = false) String busca,
                                                               @RequestParam(defaultValue = "0") int pagina,
                                                               @RequestParam(defaultValue = "20") int tamanho) {
        return produtoService.listarPublicados(busca, pagina, tamanho);
    }

    @GetMapping("/{slug}")
    public ProdutoPublicoResposta buscar(@PathVariable String slug) {
        return produtoService.buscarPublicado(slug);
    }
}
