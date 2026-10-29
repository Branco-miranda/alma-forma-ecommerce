package br.com.loja.controller;

import br.com.loja.dto.EstoqueSkuResposta;
import br.com.loja.model.StatusProduto;
import br.com.loja.service.EstoqueService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Estoque por SKU para conferir o site com o Bling e os marketplaces (exige login). */
@RestController
@RequestMapping("/api/admin/estoque")
public class EstoqueController {

    private final EstoqueService service;

    public EstoqueController(EstoqueService service) {
        this.service = service;
    }

    /** Todas as variantes em ordem de SKU; ?status=PUBLICADO filtra e ?busca=texto procura no SKU e nos nomes. */
    @GetMapping
    public List<EstoqueSkuResposta> listar(@RequestParam(required = false) StatusProduto status,
                                           @RequestParam(required = false) String busca) {
        return service.listar(status, busca);
    }
}
