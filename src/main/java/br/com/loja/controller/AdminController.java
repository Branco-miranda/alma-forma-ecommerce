package br.com.loja.controller;

import br.com.loja.dto.AdministradorResposta;
import br.com.loja.dto.TrocaSenhaRequisicao;
import br.com.loja.service.AdministradorService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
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

    /**
     * Troca a senha do admin logado (exige a atual). Troca também o ID da sessão, como no login. 204; 400 com
     * o campo errado; 429 depois de várias senhas atuais erradas.
     */
    @PutMapping("/eu/senha")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void trocarSenha(@AuthenticationPrincipal UserDetails usuario, @Valid @RequestBody TrocaSenhaRequisicao r,
                            HttpServletRequest request) {
        administradorService.trocarSenha(usuario.getUsername(), r.senhaAtual(), r.novaSenha(), request.getRemoteAddr());
        request.changeSessionId();
    }
}
