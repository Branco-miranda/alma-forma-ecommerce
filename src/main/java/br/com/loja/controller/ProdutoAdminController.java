package br.com.loja.controller;

import br.com.loja.dto.OrdemImagensRequisicao;
import br.com.loja.dto.PaginaResposta;
import br.com.loja.dto.PrecosCanalRequisicao;
import br.com.loja.dto.ProdutoAdminResposta;
import br.com.loja.dto.ProdutoRequisicao;
import br.com.loja.model.StatusProduto;
import br.com.loja.service.ImagemProdutoService;
import br.com.loja.service.ProdutoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;

/**
 * Gestão de produtos pelo painel. Está sob /api/admin/**, então exige login (ver SecurityConfig).
 * As operações que alteram o produto devolvem o produto atualizado, com margem e avisos.
 */
@RestController
@RequestMapping("/api/admin/produtos")
public class ProdutoAdminController {

    private final ProdutoService produtoService;
    private final ImagemProdutoService imagemService;

    public ProdutoAdminController(ProdutoService produtoService, ImagemProdutoService imagemService) {
        this.produtoService = produtoService;
        this.imagemService = imagemService;
    }

    @PostMapping
    public ResponseEntity<ProdutoAdminResposta> criar(@Valid @RequestBody ProdutoRequisicao requisicao) {
        ProdutoAdminResposta criado = produtoService.criar(requisicao);
        return ResponseEntity.created(URI.create("/api/admin/produtos/" + criado.id())).body(criado);
    }

    /**
     * Lista todos (rascunhos e publicados); ?status=RASCUNHO ou ?status=PUBLICADO filtra e
     * ?busca=texto procura no nome, slug e SKU.
     */
    @GetMapping
    public PaginaResposta<ProdutoAdminResposta> listar(@RequestParam(required = false) StatusProduto status,
                                                       @RequestParam(required = false) String busca,
                                                       @RequestParam(defaultValue = "0") int pagina,
                                                       @RequestParam(defaultValue = "20") int tamanho) {
        return produtoService.listarAdmin(status, busca, pagina, tamanho);
    }

    @GetMapping("/{id}")
    public ProdutoAdminResposta buscar(@PathVariable Long id) {
        return produtoService.buscarAdmin(id);
    }

    @PutMapping("/{id}")
    public ProdutoAdminResposta atualizar(@PathVariable Long id, @Valid @RequestBody ProdutoRequisicao requisicao) {
        return produtoService.atualizar(id, requisicao);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable Long id) {
        produtoService.excluir(id);
    }

    @PostMapping("/{id}/publicar")
    public ProdutoAdminResposta publicar(@PathVariable Long id) {
        return produtoService.alterarStatus(id, StatusProduto.PUBLICADO);
    }

    @PostMapping("/{id}/despublicar")
    public ProdutoAdminResposta despublicar(@PathVariable Long id) {
        return produtoService.alterarStatus(id, StatusProduto.RASCUNHO);
    }

    /** Preços no Mercado Livre e na Shopee: {"precos": [{"canal": "MERCADO_LIVRE", "preco": 59.90}]}. */
    @PutMapping("/{id}/precos-canal")
    public ProdutoAdminResposta definirPrecosCanal(@PathVariable Long id,
                                                   @Valid @RequestBody PrecosCanalRequisicao requisicao) {
        return produtoService.definirPrecosCanal(id, requisicao);
    }

    // ----- Imagens -----

    /** Upload multipart/form-data com o arquivo no campo "arquivo". */
    @PostMapping("/{id}/imagens")
    @ResponseStatus(HttpStatus.CREATED)
    public ProdutoAdminResposta enviarImagem(@PathVariable Long id, @RequestPart("arquivo") MultipartFile arquivo) {
        return imagemService.adicionar(id, arquivo);
    }

    @DeleteMapping("/{id}/imagens/{imagemId}")
    public ProdutoAdminResposta removerImagem(@PathVariable Long id, @PathVariable Long imagemId) {
        return imagemService.remover(id, imagemId);
    }

    @PutMapping("/{id}/imagens/{imagemId}/principal")
    public ProdutoAdminResposta definirImagemPrincipal(@PathVariable Long id, @PathVariable Long imagemId) {
        return imagemService.definirPrincipal(id, imagemId);
    }

    @PutMapping("/{id}/imagens/ordem")
    public ProdutoAdminResposta reordenarImagens(@PathVariable Long id,
                                                 @Valid @RequestBody OrdemImagensRequisicao requisicao) {
        return imagemService.reordenar(id, requisicao.imagemIds());
    }
}
