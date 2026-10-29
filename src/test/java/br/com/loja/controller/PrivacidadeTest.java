package br.com.loja.controller;

import br.com.loja.ConfiguracaoDeTeste;
import br.com.loja.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pedido de um cliente para apagar os dados (LGPD): o admin busca pelo e-mail e anonimiza pedidos e
 * encomendas (que ficam, sem dados pessoais), apaga imagens de referência e conversas com o e-mail.
 */
class PrivacidadeTest extends TesteDeIntegracao {

    private static final String EMAIL = "ana.cliente@exemplo.com";
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 0};

    private String tokenPedido;
    private String tokenEncomenda;

    @BeforeEach
    void montarDadosDaCliente() throws Exception {
        long filamento = criarFilamento("PLA Branco", "100.00", "5000");
        long vaso = criarProduto("Vaso canelado", "44.90");
        long peca = adicionarPeca(vaso, "Vaso", 1, 180, "60", "90", "90", "110");
        produzir(criarVariante(vaso, "Terracota", "VASO-TC", peca, filamento), 5);
        publicar(vaso);

        tokenPedido = token(criarPedido(EMAIL));
        criarPedido("outra.pessoa@exemplo.com").andExpect(status().isCreated());
        tokenEncomenda = JsonPath.read(mockMvc.perform(multipart("/api/encomendas")
                        .file(new MockMultipartFile("imagens", "gato.png", "image/png", PNG))
                        .param("nome", "Ana Cliente").param("email", EMAIL).param("whatsapp", "(11) 91234-5678")
                        .param("descricao", "Um vaso no formato do meu gato").param("personalizacao", "Nome: Mingau")
                        .with(csrf()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.token");
        postAdmin("/api/admin/encomendas/1/notas", "{\"texto\": \"Cliente mora perto, pode retirar.\"}");

        AGENTE.responderNaHora("Resposta.", "faq");
        mockMvc.perform(post("/api/chat").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"texto\": \"Meu e-mail é Ana.Cliente@exemplo.com, cadê meu pedido?\"}"))
                .andExpect(status().isAccepted());
        mockMvc.perform(post("/api/chat").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"texto\": \"Vocês entregam em Recife?\"}")).andExpect(status().isAccepted());
    }

    @Test
    void comPedidoEmAndamentoMostraMasNaoAnonimiza() throws Exception {
        buscar(EMAIL)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pedidos.length()").value(1))
                .andExpect(jsonPath("$.pedidos[0].emAndamento").value(true))
                .andExpect(jsonPath("$.encomendas.length()").value(1))
                .andExpect(jsonPath("$.imagens").value(1))
                .andExpect(jsonPath("$.conversas").value(1))
                .andExpect(jsonPath("$.podeAnonimizar").value(false));

        anonimizar(EMAIL).andExpect(status().isConflict());
        assertThat(jdbcTemplate.queryForObject("SELECT cliente_nome FROM pedidos WHERE id = 1", String.class))
                .isEqualTo("Ana Cliente");
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void anonimizaOsDadosDaClienteEPreservaOsDosOutros(CapturedOutput saida) throws Exception {
        cancelarTudo();
        String chaveImagem = jdbcTemplate.queryForObject("SELECT chave FROM encomendas_imagens", String.class);
        assertThat(Files.exists(Path.of("target/imagens-teste", chaveImagem))).isTrue();

        anonimizar(EMAIL)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pedidos").value(1))
                .andExpect(jsonPath("$.encomendas").value(1))
                .andExpect(jsonPath("$.imagens").value(1))
                .andExpect(jsonPath("$.conversas").value(1));

        Map<String, Object> pedido = jdbcTemplate.queryForMap("""
                SELECT cliente_nome, cliente_email, cliente_whatsapp, cep, logradouro, numero, bairro, cidade, uf, total,
                       anonimizado_em FROM pedidos WHERE id = 1""");
        assertThat(pedido).containsEntry("cliente_nome", "Cliente anonimizado")
                .containsEntry("cliente_email", "anonimizado-pedido-1@anonimizado.invalid")
                .containsEntry("cliente_whatsapp", "").containsEntry("cep", "00000000")
                .containsEntry("logradouro", "-").containsEntry("numero", "-").containsEntry("bairro", "-")
                .containsEntry("uf", "SP");
        assertThat(pedido.get("total")).isNotNull();
        assertThat(pedido.get("anonimizado_em")).isNotNull();
        // O link antigo deixa de funcionar.
        mockMvc.perform(get("/api/pedidos/{token}", tokenPedido)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/encomendas/{token}", tokenEncomenda)).andExpect(status().isNotFound());

        Map<String, Object> encomenda = jdbcTemplate.queryForMap(
                "SELECT cliente_nome, cliente_email, descricao, personalizacao FROM encomendas WHERE id = 1");
        assertThat(encomenda).containsEntry("cliente_nome", "Cliente anonimizado")
                .containsEntry("descricao", "[removido a pedido do cliente]").containsEntry("personalizacao", null);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM encomendas_notas", Long.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM encomendas_imagens", Long.class)).isZero();
        assertThat(Files.exists(Path.of("target/imagens-teste", chaveImagem))).isFalse();

        // Só a conversa com o e-mail sai; a outra fica.
        assertThat(jdbcTemplate.queryForList("SELECT pergunta FROM chat_mensagens", String.class))
                .containsExactly("Vocês entregam em Recife?");
        // Os dados da outra pessoa não mudam.
        assertThat(jdbcTemplate.queryForObject("SELECT cliente_email FROM pedidos WHERE id = 2", String.class))
                .isEqualTo("outra.pessoa@exemplo.com");

        // Registro do atendimento sem o e-mail, e log sem o e-mail.
        Map<String, Object> registro = jdbcTemplate.queryForMap("SELECT * FROM solicitacoes_privacidade");
        assertThat(registro).containsEntry("atendida_por", "admin@teste.local").containsEntry("pedidos", 1);
        assertThat(registro.values().toString()).doesNotContain(EMAIL);
        assertThat(saida.getAll()).contains("Privacidade: dados anonimizados").doesNotContain(EMAIL);

        // Buscar de novo não acha mais nada.
        buscar(EMAIL).andExpect(jsonPath("$.pedidos.length()").value(0))
                .andExpect(jsonPath("$.encomendas.length()").value(0))
                .andExpect(jsonPath("$.conversas").value(0));
    }

    @Test
    void exigeLogin() throws Exception {
        mockMvc.perform(get("/api/admin/privacidade").param("email", EMAIL)).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/admin/privacidade/anonimizar").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"" + EMAIL + "\"}")).andExpect(status().isUnauthorized());
    }

    // ---------- Ajudantes ----------

    private void cancelarTudo() throws Exception {
        postAdmin("/api/admin/pedidos/1/status", "{\"status\": \"CANCELADO\"}");
        postAdmin("/api/admin/encomendas/1/status", "{\"status\": \"CANCELADA\"}");
    }

    private ResultActions criarPedido(String email) throws Exception {
        return mockMvc.perform(post("/api/pedidos").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"itens": [{"sku": "VASO-TC", "quantidade": 1}],
                         "cliente": {"nome": "Ana Cliente", "email": "%s", "whatsapp": "(11) 91234-5678"},
                         "endereco": {"cep": "%s", "logradouro": "Rua das Flores", "numero": "100",
                                      "bairro": "Centro", "cidade": "São Paulo", "uf": "SP"},
                         "freteOpcao": "me-1", "metodoPagamento": "PIX"}
                        """.formatted(email, ConfiguracaoDeTeste.CEP_SE)));
    }

    private static String token(ResultActions resultado) throws Exception {
        return JsonPath.read(resultado.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.token");
    }

    private ResultActions buscar(String email) throws Exception {
        return mockMvc.perform(get("/api/admin/privacidade").param("email", email).with(ADMIN));
    }

    private ResultActions anonimizar(String email) throws Exception {
        return mockMvc.perform(post("/api/admin/privacidade/anonimizar").with(ADMIN).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"email\": \"" + email + "\"}"));
    }
}
