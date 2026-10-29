package br.com.loja.controller;

import br.com.loja.dto.LojaResposta;
import br.com.loja.service.ConfiguracaoService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Dados públicos da loja, usados pela vitrine (título da página, rodapé e páginas legais). Sem login. */
@RestController
public class LojaController {

    private final ConfiguracaoService configuracaoService;

    public LojaController(ConfiguracaoService configuracaoService) {
        this.configuracaoService = configuracaoService;
    }

    @GetMapping("/api/loja")
    public LojaResposta loja() {
        return configuracaoService.dadosPublicosDaLoja();
    }
}
