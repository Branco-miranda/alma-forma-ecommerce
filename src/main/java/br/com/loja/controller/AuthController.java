package br.com.loja.controller;

import br.com.loja.dto.AdministradorResposta;
import br.com.loja.dto.CsrfTokenResposta;
import br.com.loja.dto.ErroResposta;
import br.com.loja.dto.LoginRequisicao;
import br.com.loja.service.AdministradorService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Login e token CSRF. O logout (POST /api/auth/logout) é tratado pelo próprio Spring Security,
 * configurado em SecurityConfig.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final AdministradorService administradorService;

    public AuthController(AuthenticationManager authenticationManager,
                          SecurityContextRepository securityContextRepository,
                          AdministradorService administradorService) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.administradorService = administradorService;
    }

    /** O front-end chama este endpoint antes do login para obter o token CSRF. */
    @GetMapping("/csrf")
    public CsrfTokenResposta csrf(CsrfToken token) {
        return new CsrfTokenResposta(token.getHeaderName(), token.getToken());
    }

    @PostMapping("/login")
    public AdministradorResposta login(@RequestBody LoginRequisicao requisicao,
                                       HttpServletRequest request, HttpServletResponse response) {
        if (requisicao.email() == null || requisicao.email().isBlank()
                || requisicao.senha() == null || requisicao.senha().isEmpty()) {
            throw new BadCredentialsException("E-mail ou senha não informados");
        }

        // Lança AuthenticationException se o e-mail não existir, a senha estiver errada ou o admin estiver inativo.
        Authentication autenticacao = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(
                        AdministradorService.normalizarEmail(requisicao.email()), requisicao.senha()));

        // Troca o ID da sessão no login para evitar "session fixation"
        // (alguém que conhecia o ID da sessão anônima não herda a sessão autenticada).
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }

        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(autenticacao);
        SecurityContextHolder.setContext(contexto);
        // Grava a autenticação na sessão; a partir daqui o cookie LOJA_SESSAO identifica o admin logado.
        securityContextRepository.saveContext(contexto, request, response);

        return administradorService.buscarPorEmail(autenticacao.getName())
                .map(AdministradorResposta::de)
                .orElseThrow();
    }

    /**
     * Mensagem propositalmente genérica: não revela se o e-mail existe ou se só a senha está errada.
     */
    @ExceptionHandler(AuthenticationException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ErroResposta falhaNoLogin() {
        return new ErroResposta("E-mail ou senha inválidos.");
    }
}
