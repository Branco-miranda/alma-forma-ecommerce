package br.com.loja.controller;

import br.com.loja.TesteDeIntegracao;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Preparo para produção: bloqueio do login depois de várias senhas erradas (por e-mail e por IP), troca de
 * senha do admin, cabeçalhos de segurança, CORS só para a loja e limite de tamanho das requisições.
 */
class SegurancaTest extends TesteDeIntegracao {

    /** Um admin só deste teste: trocar a senha do admin inicial atrapalharia os outros testes. */
    private static final String EMAIL = "seguranca@teste.local";
    private static final String SENHA = "senha-certa-123";

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void criarAdmin() {
        jdbcTemplate.update("INSERT INTO administradores (nome, email, senha_hash) VALUES ('Teste', ?, ?)",
                EMAIL, passwordEncoder.encode(SENHA));
    }

    @AfterEach
    void apagarAdmin() {
        jdbcTemplate.update("DELETE FROM administradores WHERE email = ?", EMAIL);
    }

    // ---------- Limite de tentativas de login ----------

    @Test
    void cincoSenhasErradasBloqueiamOEmailMesmoComASenhaCerta() throws Exception {
        for (int i = 0; i < 4; i++) {
            login(EMAIL, "errada-" + i, "10.0.0.1").andExpect(status().isUnauthorized());
        }
        login(EMAIL, "errada-5", "10.0.0.1").andExpect(status().isUnauthorized());

        // Bloqueado: nem a senha certa entra, e de outro IP também não.
        login(EMAIL, SENHA, "10.0.0.2")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.erro").value(containsString("Muitas tentativas de login")))
                .andExpect(jsonPath("$.erro").value(containsString("15 minutos")));
        // O bloqueio é do e-mail: outro admin entra normalmente.
        login("admin@teste.local", "senha-de-teste-123", "10.0.0.2").andExpect(status().isOk());
    }

    @Test
    void emailQueNaoExisteTambemEBloqueadoComAMesmaResposta() throws Exception {
        for (int i = 0; i < 5; i++) {
            login("nao-existe@teste.local", "errada", "10.0.0.3").andExpect(status().isUnauthorized());
        }
        login("nao-existe@teste.local", "errada", "10.0.0.4").andExpect(status().isTooManyRequests());
    }

    @Test
    void loginCertoZeraAsFalhasDoEmail() throws Exception {
        for (int i = 0; i < 4; i++) {
            login(EMAIL, "errada", "10.0.0.5").andExpect(status().isUnauthorized());
        }
        login(EMAIL, SENHA, "10.0.0.5").andExpect(status().isOk());
        for (int i = 0; i < 4; i++) {
            login(EMAIL, "errada", "10.0.0.5").andExpect(status().isUnauthorized());
        }
        login(EMAIL, SENHA, "10.0.0.5").andExpect(status().isOk());
    }

    @Test
    void muitasFalhasDoMesmoIpBloqueiamOIp() throws Exception {
        // 20 falhas de um IP, espalhadas por e-mails diferentes (ninguém chega a 5 por e-mail).
        for (int i = 0; i < 20; i++) {
            login("tentativa" + (i % 5) + "-" + (i / 5) + "@teste.local", "errada", "10.9.9.9")
                    .andExpect(status().isUnauthorized());
        }
        login(EMAIL, SENHA, "10.9.9.9").andExpect(status().isTooManyRequests());
        login(EMAIL, SENHA, "10.9.9.8").andExpect(status().isOk());
    }

    // ---------- Troca de senha ----------

    @Test
    void trocaASenhaConferindoAAtual() throws Exception {
        trocarSenha(SENHA, "nova-senha-forte-456").andExpect(status().isNoContent());

        login(EMAIL, SENHA, "10.0.1.1").andExpect(status().isUnauthorized());
        login(EMAIL, "nova-senha-forte-456", "10.0.1.1").andExpect(status().isOk());
    }

    @Test
    void trocaDeSenhaRecusaAtualErradaSenhaCurtaIgualOuLongaDemais() throws Exception {
        trocarSenha("errada", "nova-senha-forte-456").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.senhaAtual").value("Senha atual incorreta."));
        trocarSenha(SENHA, "curta").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.novaSenha").value(containsString("pelo menos 8")));
        trocarSenha(SENHA, SENHA).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.novaSenha").value(containsString("diferente da atual")));
        // 73 bytes: o BCrypt ignoraria o que passa de 72.
        trocarSenha(SENHA, "a".repeat(73)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.novaSenha").value(containsString("72")));
        login(EMAIL, SENHA, "10.0.1.2").andExpect(status().isOk());
    }

    @Test
    void senhaAtualErradaNaTrocaContaComoTentativaDeLogin() throws Exception {
        for (int i = 0; i < 5; i++) {
            trocarSenha("errada-" + i, "nova-senha-forte-456").andExpect(status().isBadRequest());
        }
        trocarSenha(SENHA, "nova-senha-forte-456").andExpect(status().isTooManyRequests());
        login(EMAIL, SENHA, "10.0.1.3").andExpect(status().isTooManyRequests());
    }

    @Test
    void trocaDeSenhaExigeLoginECsrf() throws Exception {
        mockMvc.perform(put("/api/admin/eu/senha").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(trocaJson(SENHA, "nova-senha-forte-456"))).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/admin/eu/senha").with(user(EMAIL).roles("ADMIN")).contentType(MediaType.APPLICATION_JSON)
                .content(trocaJson(SENHA, "nova-senha-forte-456"))).andExpect(status().isForbidden());
    }

    // ---------- Cabeçalhos ----------

    @Test
    void respostasTrazemOsCabecalhosDeSeguranca() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self'")))
                .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                .andExpect(header().string("Permissions-Policy", containsString("camera=()")));
        // HSTS só vale em HTTPS (num acesso HTTP o navegador ignoraria).
        mockMvc.perform(get("/api/saude").secure(true))
                .andExpect(header().string("Strict-Transport-Security", containsString("max-age=31536000")));
    }

    // ---------- CORS ----------

    @Test
    void outroSiteNaoChamaAApiPeloNavegador() throws Exception {
        mockMvc.perform(get("/api/loja").header("Origin", "https://site-malicioso.example"))
                .andExpect(status().isForbidden());
        mockMvc.perform(options("/api/pedidos").header("Origin", "https://site-malicioso.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());

        // A própria loja (LOJA_URL_PUBLICA) pode, com cookie.
        mockMvc.perform(get("/api/loja").header("Origin", "http://localhost:8080"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:8080"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

    // ---------- Tamanho das requisições ----------

    @Test
    void corpoJsonAcimaDe1MbERecusadoSemSerLido() throws Exception {
        byte[] grande = ("{\"texto\": \"" + "a".repeat(1_100_000) + "\"}").getBytes();
        mockMvc.perform(post("/api/chat").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(grande))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.erro").value("Requisição grande demais."));
        assertThat(AGENTE.recebidas()).isEmpty();
    }

    // ---------- Ajudantes ----------

    private ResultActions login(String email, String senha, String ip) throws Exception {
        return mockMvc.perform(post("/api/auth/login").with(csrf()).with(r -> {
            r.setRemoteAddr(ip);
            return r;
        }).contentType(MediaType.APPLICATION_JSON).content("""
                {"email": "%s", "senha": "%s"}""".formatted(email, senha)));
    }

    private ResultActions trocarSenha(String atual, String nova) throws Exception {
        return mockMvc.perform(put("/api/admin/eu/senha").with(user(EMAIL).roles("ADMIN")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(trocaJson(atual, nova)));
    }

    private static String trocaJson(String atual, String nova) {
        return "{\"senhaAtual\": \"%s\", \"novaSenha\": \"%s\"}".formatted(atual, nova);
    }
}
