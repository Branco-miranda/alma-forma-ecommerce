package br.com.loja.controller;

import br.com.loja.dto.ConfiguracaoRequisicao;
import br.com.loja.dto.ConfiguracaoResposta;
import br.com.loja.dto.DadosEmpresaRequisicao;
import br.com.loja.dto.LojaResposta;
import br.com.loja.service.ConfiguracaoService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Parâmetros do cálculo de custo, volume da impressora, frete e dados da empresa (exige login). */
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

    /** Razão social, CNPJ, e-mail, WhatsApp e endereço do rodapé e das páginas legais. */
    @PutMapping("/empresa")
    public LojaResposta atualizarEmpresa(@Valid @RequestBody DadosEmpresaRequisicao r) {
        return service.atualizarEmpresa(r);
    }
}
