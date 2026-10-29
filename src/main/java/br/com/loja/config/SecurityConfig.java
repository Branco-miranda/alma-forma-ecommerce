package br.com.loja.config;

import br.com.loja.service.AdministradorUserDetailsService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;

/**
 * Decisões de segurança:
 * <ul>
 *   <li><b>Sessão por cookie</b> (e não JWT): o front-end é servido pelo mesmo servidor, então o
 *       cookie HttpOnly é mais simples e mais seguro (o JavaScript não consegue ler o cookie) e o
 *       logout invalida a sessão de verdade no servidor.</li>
 *   <li><b>CSRF ligado</b>: como o navegador envia o cookie automaticamente, toda requisição que
 *       altera estado (POST/PUT/DELETE) precisa do token CSRF, obtido em GET /api/auth/csrf e enviado
 *       no cabeçalho X-CSRF-TOKEN.</li>
 *   <li><b>Login via JSON</b> em POST /api/auth/login (ver AuthController) em vez do formulário
 *       padrão do Spring, que redireciona para páginas HTML.</li>
 *   <li><b>Respostas 401</b> em vez de redirecionar para uma tela de login: quem decide o que
 *       mostrar é o front-end.</li>
 * </ul>
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityContextRepository securityContextRepository)
            throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/saude", "/api/auth/**").permitAll()
                        // Vitrine: só leitura (GET) é pública. POST/PUT/DELETE em /api/produtos caem no denyAll.
                        .requestMatchers(HttpMethod.GET, "/api/produtos", "/api/produtos/*", "/api/loja").permitAll()
                        // Encomendas personalizadas: o cliente cria e acompanha pelo token (sem login).
                        .requestMatchers(HttpMethod.POST, "/api/encomendas", "/api/encomendas/*/aprovar",
                                "/api/encomendas/*/recusar").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/encomendas/*").permitAll()
                        // Vitrine: conferência do carrinho (só lê o banco; preço sempre vem do servidor).
                        .requestMatchers(HttpMethod.POST, "/api/carrinho/conferir").permitAll()
                        // Checkout como convidado: CEP, resumo, frete, criar pedido e acompanhar pelo token.
                        .requestMatchers(HttpMethod.GET, "/api/cep/*", "/api/pedidos/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/checkout/resumo", "/api/frete/cotar", "/api/pedidos",
                                "/api/funil").permitAll()
                        // Pagamento pelo token do link: abrir a página do gateway e conferir ao voltar.
                        .requestMatchers(HttpMethod.POST, "/api/pedidos/*/pagamento", "/api/pedidos/*/pagamento/conferir",
                                "/api/encomendas/*/pagamento", "/api/encomendas/*/pagamento/conferir").permitAll()
                        // Chat de atendimento: enviar a pergunta, consultar a resposta e reabrir a conversa pelo token.
                        .requestMatchers(HttpMethod.POST, "/api/chat").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/chat/*", "/api/chat/conversas/*").permitAll()
                        // Webhook do gateway: sem login; a autenticidade vem da assinatura (ver MercadoPagoGateway).
                        .requestMatchers(HttpMethod.POST, "/api/pagamentos/webhook").permitAll()
                        .requestMatchers("/api/admin/**").hasRole(AdministradorUserDetailsService.PAPEL_ADMIN)
                        // Negar por padrão: qualquer rota de API nova fica bloqueada até ser liberada aqui.
                        .requestMatchers("/api/**").denyAll()
                        // Demais caminhos são os arquivos estáticos do front-end (pasta static) e as
                        // imagens dos produtos em /imagens/** (nomes aleatórios, impossíveis de adivinhar).
                        .anyRequest().permitAll())
                // O mesmo repositório usado aqui é usado pelo AuthController para gravar o login na sessão.
                // O gateway não tem como mandar o token CSRF; a notificação é conferida pela assinatura e,
                // mesmo assim, só serve para dizer qual pagamento consultar na API do gateway.
                .csrf(csrf -> csrf.ignoringRequestMatchers("/api/pagamentos/webhook"))
                .securityContext(ctx -> ctx.securityContextRepository(securityContextRepository))
                .exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                // Content-Security-Policy: o navegador só executa scripts e carrega estilos do próprio
                // site. Mesmo que algum texto malicioso escape para a página, ele não roda. Por isso o
                // painel não tem scripts nem estilos inline, e nada vem de CDN.
                .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(
                        "default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data: blob:; "
                                + "font-src 'self' data:; connect-src 'self'; object-src 'none'; base-uri 'self'; "
                                + "form-action 'self'; frame-ancestors 'none'")))
                .logout(logout -> logout
                        .logoutUrl("/api/auth/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT))
                        .deleteCookies("LOJA_SESSAO"))
                // Desligados: não queremos telas HTML do Spring nem o pop-up de usuário/senha do navegador.
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable());

        return http.build();
    }

    /** Guarda a autenticação na sessão HTTP (identificada pelo cookie LOJA_SESSAO). */
    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    /**
     * BCrypt: algoritmo lento de propósito e com "salt" aleatório por senha, o que torna ataques de
     * força bruta contra hashes vazados caros. Custo 10 (padrão) = ~100 ms por verificação.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Verifica e-mail/senha consultando a tabela de administradores e comparando o hash BCrypt. */
    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                                       PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }
}
