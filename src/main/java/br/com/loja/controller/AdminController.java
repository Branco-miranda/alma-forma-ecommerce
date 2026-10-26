package br.com.loja.controller;

import br.com.loja.dto.AdministradorResposta;
import br.com.loja.service.AdministradorService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rotas do painel administrativo. Tudo sob /api/admin/** exige login (ver SecurityConfig).
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdministradorService administradorService;

    public AdminController(AdministradorService administradorService) {
        this.administradorService = administradorService;
    }

    /** Retorna o administrador logado; o painel usará isto para saber se a sessão ainda é válida. */
    @GetMapping("/eu")
    public AdministradorResposta eu(@AuthenticationPrincipal UserDetails usuario) {
        return administradorService.buscarPorEmail(usuario.getUsername())
                .map(AdministradorResposta::de)
                .orElseThrow();
    }
}
