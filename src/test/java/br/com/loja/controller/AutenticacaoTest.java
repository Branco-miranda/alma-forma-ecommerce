package br.com.loja.controller;

import br.com.loja.TesteDeIntegracao;
import br.com.loja.model.Administrador;
import br.com.loja.repository.AdministradorRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Login do administrador. O admin inicial vem do application-test.properties.
 */
class AutenticacaoTest extends TesteDeIntegracao {

    private static final String EMAIL = "admin@teste.local";
    private static final String SENHA = "senha-de-teste-123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdministradorRepository administradorRepository;

    @Test
    void loginComSenhaCorretaCriaSessaoQueDaAcessoARotaProtegida() throws Exception {
        MvcResult resultado = mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(EMAIL, SENHA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.senhaHash").doesNotExist())
                .andReturn();

        MockHttpSession sessao = (MockHttpSession) resultado.getRequest().getSession(false);
        assertThat(sessao).isNotNull();

        // Com a sessão do login, a rota protegida responde normalmente.
        mockMvc.perform(get("/api/admin/eu").session(sessao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(EMAIL));
    }

    @Test
    void loginAceitaEmailComMaiusculasEEspacos() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("  Admin@Teste.LOCAL ", SENHA)))
                .andExpect(status().isOk());
    }

    @Test
    void loginComSenhaErradaRetorna401ENaoAutentica() throws Exception {
        MvcResult resultado = mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(EMAIL, "senha-errada")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value("E-mail ou senha inválidos."))
                .andReturn();

        // Mesmo reaproveitando a sessão (se houver), a rota protegida continua bloqueada.
        MockHttpSession sessao = (MockHttpSession) resultado.getRequest().getSession(true);
        mockMvc.perform(get("/api/admin/eu").session(sessao))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginComEmailInexistenteRetornaAMesmaMensagemGenerica() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("ninguem@teste.local", SENHA)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value("E-mail ou senha inválidos."));
    }

    @Test
    void rotaProtegidaSemLoginRetorna401() throws Exception {
        mockMvc.perform(get("/api/admin/eu"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginSemTokenCsrfERecusado() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(EMAIL, SENHA)))
                .andExpect(status().isForbidden());
    }

    @Test
    void administradorInicialFoiCriadoComSenhaEmBCrypt() {
        Administrador admin = administradorRepository.findByEmail(EMAIL).orElseThrow();

        assertThat(admin.getSenhaHash())
                .isNotEqualTo(SENHA)
                .startsWith("$2"); // prefixo dos hashes BCrypt
    }

    @Test
    void saudeRespondeSemAutenticacao() throws Exception {
        mockMvc.perform(get("/api/saude"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    private static String json(String email, String senha) {
        return """
                {"email": "%s", "senha": "%s"}
                """.formatted(email, senha);
    }
}
