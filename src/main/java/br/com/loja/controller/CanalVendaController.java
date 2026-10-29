package br.com.loja.controller;

import br.com.loja.dto.CanaisRequisicao;
import br.com.loja.dto.CanaisResposta;
import br.com.loja.service.ConfiguracaoService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Comissão e taxa de cada canal de venda e estoque enviado aos canais para itens sob encomenda (exige login). */
@RestController
@RequestMapping("/api/admin/canais")
public class CanalVendaController {

    private final ConfiguracaoService service;

    public CanalVendaController(ConfiguracaoService service) {
        this.service = service;
    }

    @GetMapping
    public CanaisResposta buscar() {
        return service.buscarCanais();
    }

    @PutMapping
    public CanaisResposta atualizar(@Valid @RequestBody CanaisRequisicao r) {
        return service.atualizarCanais(r);
    }
}
