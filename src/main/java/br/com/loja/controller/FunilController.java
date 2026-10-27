package br.com.loja.controller;

import br.com.loja.dto.PedidoAcoesRequisicao;
import br.com.loja.model.EtapaFunil;
import br.com.loja.service.FunilService;
import br.com.loja.service.excecao.CampoInvalidoException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * A vitrine avisa as etapas do funil que só ela enxerga (produto visto, adicionado ao carrinho,
 * checkout iniciado). Nada identifica o visitante: só soma +1 na contagem do dia.
 */
@RestController
public class FunilController {

    private final FunilService service;

    public FunilController(FunilService service) {
        this.service = service;
    }

    @PostMapping("/api/funil")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void registrar(@Valid @RequestBody PedidoAcoesRequisicao.Funil r) {
        if (!EtapaFunil.REGISTRAVEIS_PELA_VITRINE.contains(r.etapa())) {
            throw new CampoInvalidoException("etapa", "Etapa registrada só pelo servidor.");
        }
        service.registrar(r.etapa());
    }
}
