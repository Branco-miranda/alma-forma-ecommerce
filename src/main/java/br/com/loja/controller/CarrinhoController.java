package br.com.loja.controller;

import br.com.loja.dto.CarrinhoRequisicao;
import br.com.loja.dto.CarrinhoResposta;
import br.com.loja.service.CarrinhoService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Conferência pública do carrinho (sem login; exige o token CSRF, como todo POST).
 * Não grava nada: o carrinho continua no navegador até o checkout (próxima etapa).
 */
@RestController
public class CarrinhoController {

    private final CarrinhoService service;

    public CarrinhoController(CarrinhoService service) {
        this.service = service;
    }

    @PostMapping("/api/carrinho/conferir")
    public CarrinhoResposta conferir(@Valid @RequestBody CarrinhoRequisicao requisicao) {
        return service.conferir(requisicao);
    }
}
