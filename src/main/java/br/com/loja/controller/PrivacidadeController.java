package br.com.loja.controller;

import br.com.loja.dto.AnonimizacaoRequisicao;
import br.com.loja.dto.PrivacidadeResposta;
import br.com.loja.service.PrivacidadeService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Pedidos de titulares de dados (LGPD), atendidos pelo admin no painel (exige login). */
@RestController
@RequestMapping("/api/admin/privacidade")
public class PrivacidadeController {

    private final PrivacidadeService service;

    public PrivacidadeController(PrivacidadeService service) {
        this.service = service;
    }

    /** O que a loja guarda ligado a este e-mail (pedidos, encomendas, imagens e conversas). */
    @GetMapping
    public PrivacidadeResposta buscar(@RequestParam String email) {
        return service.buscar(email);
    }

    /** Anonimiza (ver PrivacidadeService). 409 se houver pedido ou encomenda em andamento. */
    @PostMapping("/anonimizar")
    public PrivacidadeResposta.Resultado anonimizar(@Valid @RequestBody AnonimizacaoRequisicao r,
                                                    @AuthenticationPrincipal UserDetails admin) {
        return service.anonimizar(r.email(), admin.getUsername());
    }
}
