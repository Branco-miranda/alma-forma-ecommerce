package br.com.loja.controller;

import br.com.loja.dto.ConfiguracaoRequisicao;
import br.com.loja.dto.ConfiguracaoResposta;
import br.com.loja.service.ConfiguracaoService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Parâmetros do cálculo de custo e volume da impressora (exige login). */
@RestController
@RequestMapping("/api/admin/configuracoes")
public class ConfiguracaoController {

    private final ConfiguracaoService service;

    public ConfiguracaoController(ConfiguracaoService service) {
        this.service = service;
    }

    @GetMapping
    public ConfiguracaoResposta buscar() {
        return service.buscar();
    }

    @PutMapping
    public ConfiguracaoResposta atualizar(@Valid @RequestBody ConfiguracaoRequisicao r) {
        return service.atualizar(r);
    }
}
