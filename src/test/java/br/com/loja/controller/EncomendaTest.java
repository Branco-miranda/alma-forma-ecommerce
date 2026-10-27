package br.com.loja.controller;

import br.com.loja.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Encomendas personalizadas: formulário público, link de acompanhamento e gestão pelo admin. */
class EncomendaTest extends TesteDeIntegracao {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 0};
    private static final byte[] GIF = {'G', 'I', 'F', '8', '9', 'a', 1, 0, 1, 0, 0, 0};

    // ---------- Criação pública ----------

    @Test
    void criaEncomendaComImagensQueSoOAdminVe() throws Exception {
        String resposta = mockMvc.perform(formulario("ana@exemplo.com")
                        .file(png()).file(png()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SOLICITADA"))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(resposta, "$.token");
        assertThat(token).hasSizeGreaterThanOrEqualTo(40);

        long id = idDaUltimaEncomenda();
        String detalhe = mockMvc.perform(get("/api/admin/encomendas/{id}", id).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cliente.email").value("ana@exemplo.com"))
                .andExpect(jsonPath("$.imagens", hasSize(2)))
                .andExpect(jsonPath("$.historico[0].status").value("SOLICITADA"))
                .andExpect(jsonPath("$.historico[0].autor").value("cliente"))
                .andReturn().getResponse().getContentAsString();

        String urlImagem = JsonPath.read(detalhe, "$.imagens[0].url");
        mockMvc.perform(get(urlImagem).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"));
        mockMvc.perform(get(urlImagem))
                .andExpect(status().isUnauthorized());
        // A pasta das encomendas não é servida em /imagens (só a de produtos é).
        mockMvc.perform(get("/imagens/encomendas/" + id + "/qualquer.png"))
                .andExpect(status().isNotFound());
    }

    @Test
    void campoIscaPreenchidoFingeSucessoMasNaoGrava() throws Exception {
        mockMvc.perform(formulario("robo@exemplo.com").param("website", "http://spam.exemplo"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isString());

        mockMvc.perform(get("/api/admin/encomendas").with(ADMIN))
                .andExpect(jsonPath("$.totalElementos").value(0));
    }

    @Test
    void validaCamposObrigatorios() throws Exception {
        mockMvc.perform(multipart("/api/encomendas").with(csrf())
                        .param("email", "nao-e-email")
                        .param("whatsapp", "123"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.nome").value("Informe seu nome."))
                .andExpect(jsonPath("$.campos.email").value("E-mail inválido."))
                .andExpect(jsonPath("$.campos.whatsapp").exists())
                .andExpect(jsonPath("$.campos.descricao").value("Descreva o que você quer."));
    }

    @Test
    void uploadDeTipoInvalidoERecusadoSemGravarNada() throws Exception {
        MockMultipartFile gifDisfarcado = new MockMultipartFile("imagens", "foto.png", "image/png", GIF);

        mockMvc.perform(formulario("ana@exemplo.com").file(png()).file(gifDisfarcado))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.erro", containsString("JPEG, PNG ou WEBP")));

        mockMvc.perform(get("/api/admin/encomendas").with(ADMIN))
                .andExpect(jsonPath("$.totalElementos").value(0));
    }

    @Test
    void aceitaNoMaximoTresImagens() throws Exception {
        mockMvc.perform(formulario("ana@exemplo.com").file(png()).file(png()).file(png()).file(png()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro", containsString("no máximo 3")));
    }

    @Test
    void produtoBasePrecisaEstarPublicado() throws Exception {
        long rascunho = criarProduto("Produto em rascunho", "10.00");

        mockMvc.perform(formulario("ana@exemplo.com").param("produtoBaseId", String.valueOf(rascunho)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.produtoBaseId").value("Produto não encontrado no catálogo."));
    }

    // ---------- Limites de criação ----------

    @Test
    void limitaCriacaoPorEmail() throws Exception {
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(formulario("Mesmo@Exemplo.com").with(ip("10.0.0." + i)))
                    .andExpect(status().isCreated());
        }

        // O e-mail é comparado sem diferenciar maiúsculas.
        mockMvc.perform(formulario("mesmo@exemplo.com").with(ip("10.0.0.99")))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.erro", containsString("últimas 24 horas")));
    }

    @Test
    void limitaCriacaoPorIp() throws Exception {
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(formulario("cliente" + i + "@exemplo.com").with(ip("10.1.1.1")))
                    .andExpect(status().isCreated());
        }

        mockMvc.perform(formulario("outro@exemplo.com").with(ip("10.1.1.1")))
                .andExpect(status().isTooManyRequests());
        // Outro IP continua podendo.
        mockMvc.perform(formulario("outro@exemplo.com").with(ip("10.2.2.2")))
                .andExpect(status().isCreated());
    }

    // ---------- Link público ----------

    @Test
    void tokenInexistenteResponde404() throws Exception {
        String token = "nao-existe-este-token-de-encomenda-1234567890";
        mockMvc.perform(get("/api/encomendas/{token}", token)).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/encomendas/{token}/aprovar", token).with(csrf())).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/encomendas/{token}/recusar", token).with(csrf())).andExpect(status().isNotFound());
    }

    @Test
    void rotaPublicaMostraOrcamentoMasNuncaDadosInternos() throws Exception {
        String token = criarEncomenda("ana@exemplo.com");
        long id = idDaUltimaEncomenda();
        long filamento = criarFilamento("PLA Branco", "100.00", "1000");
        putAdmin("/api/admin/encomendas/" + id + "/estimativa", estimativaJson(filamento));
        putAdmin("/api/admin/encomendas/" + id + "/orcamento", orcamentoJson("120.00", null, 7));
        postAdmin("/api/admin/encomendas/" + id + "/notas", "{\"texto\": \"Nota secreta: cliente exigente\"}");

        String publica = mockMvc.perform(get("/api/encomendas/{token}", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ORCADA"))
                .andExpect(jsonPath("$.orcamento.valorTotal").value(120.0))
                .andExpect(jsonPath("$.orcamento.percentualSinal").value(50.0)) // padrão das configurações
                .andExpect(jsonPath("$.orcamento.valorSinal").value(60.0))
                .andExpect(jsonPath("$.orcamento.prazoDias").value(7))
                .andExpect(jsonPath("$.orcamento.observacao").value("Fica pronto em 7 dias."))
                .andExpect(jsonPath("$.podeResponder").value(true))
                .andExpect(jsonPath("$.historico[*].status", hasItem("ORCADA")))
                .andReturn().getResponse().getContentAsString();

        assertThat(publica).doesNotContain("\"custo", "\"estimativa", "precoSugerido", "\"notas", "Nota secreta",
                "\"autor", "admin@teste.local", "ana@exemplo.com", "\"cliente", "11 91234-5678", "\"token");
    }

    @Test
    void orcamentoVencidoNaoPodeSerAprovado() throws Exception {
        String token = criarEncomenda("ana@exemplo.com");
        long id = idDaUltimaEncomenda();
        putAdmin("/api/admin/encomendas/" + id + "/orcamento", orcamentoJson("80.00", "30", 7));
        jdbcTemplate.update("UPDATE encomendas SET orcamento_valido_ate = ? WHERE id = ?",
                LocalDate.now().minusDays(3), id);

        mockMvc.perform(get("/api/encomendas/{token}", token))
                .andExpect(jsonPath("$.orcamento.vencido").value(true))
                .andExpect(jsonPath("$.podeResponder").value(false));
        mockMvc.perform(post("/api/encomendas/{token}/aprovar", token).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro", containsString("venceu")));
    }

    @Test
    void clientePodeRecusarOrcamento() throws Exception {
        String token = criarEncomenda("ana@exemplo.com");
        long id = idDaUltimaEncomenda();
        putAdmin("/api/admin/encomendas/" + id + "/orcamento", orcamentoJson("80.00", null, 7));

        mockMvc.perform(post("/api/encomendas/{token}/recusar", token).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECUSADA"))
                .andExpect(jsonPath("$.podeResponder").value(false));
        // RECUSADA é final.
        mockMvc.perform(post("/api/encomendas/{token}/aprovar", token).with(csrf()))
                .andExpect(status().isConflict());
    }

    // ---------- Transições ----------

    @Test
    void fluxoCompletoComTransicoesValidasESinalPagoCriandoItemNaFila() throws Exception {
        String token = criarEncomenda("ana@exemplo.com");
        long id = idDaUltimaEncomenda();
        long filamento = criarFilamento("PLA Branco", "100.00", "1000");

        mudarStatus(id, "EM_ANALISE").andExpect(status().isOk());
        putAdmin("/api/admin/encomendas/" + id + "/estimativa", estimativaJson(filamento));
        putAdmin("/api/admin/encomendas/" + id + "/orcamento", orcamentoJson("150.00", "40", 10));
        // Aprovado o orçamento, a encomenda passa sozinha a aguardar o sinal (o cliente já pode pagar pelo link).
        mockMvc.perform(post("/api/encomendas/{token}/aprovar", token).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AGUARDANDO_SINAL"))
                .andExpect(jsonPath("$.podePagarSinal").value(true))
                .andExpect(jsonPath("$.historico[-2].status").value("APROVADA_PELO_CLIENTE"));

        // Sinal pago à mão pelo admin (ex.: Pix direto): entra na fila (origem ENCOMENDA) e vai sozinho para NA_FILA.
        mudarStatus(id, "SINAL_PAGO")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NA_FILA"))
                .andExpect(jsonPath("$.historico[-2].status").value("SINAL_PAGO"))
                .andExpect(jsonPath("$.historico[-2].autor").value("admin@teste.local"))
                .andExpect(jsonPath("$.historico[-1].status").value("NA_FILA"))
                .andExpect(jsonPath("$.historico[-1].autor").value("sistema"));
        mockMvc.perform(get("/api/admin/fila").with(ADMIN))
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].origem").value("ENCOMENDA"))
                .andExpect(jsonPath("$.itens[0].encomendaId").value((int) id))
                .andExpect(jsonPath("$.itens[0].tempoImpressaoMin").value(120)) // da estimativa
                .andExpect(jsonPath("$.itens[0].tempoTotalMin").value(150));

        mudarStatus(id, "EM_PRODUCAO").andExpect(status().isOk());
        // Pronta: sai da fila.
        mudarStatus(id, "PRONTA").andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/fila").with(ADMIN))
                .andExpect(jsonPath("$.itens", hasSize(0)));
        mudarStatus(id, "ENVIADA").andExpect(status().isOk());
        mudarStatus(id, "CONCLUIDA")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proximosStatus", hasSize(0)))
                // SOLICITADA, EM_ANALISE, ORCADA, APROVADA, AGUARDANDO_SINAL, SINAL_PAGO, NA_FILA,
                // EM_PRODUCAO, PRONTA, ENVIADA, CONCLUIDA
                .andExpect(jsonPath("$.historico", hasSize(11)));

        // CONCLUIDA é final.
        mudarStatus(id, "CANCELADA").andExpect(status().isConflict());
    }

    @Test
    void transicoesInvalidasSaoRecusadas() throws Exception {
        String token = criarEncomenda("ana@exemplo.com");
        long id = idDaUltimaEncomenda();

        mudarStatus(id, "PRONTA")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro").value("Não é possível passar de SOLICITADA para PRONTA."));
        mudarStatus(id, "SINAL_PAGO").andExpect(status().isConflict());
        // ORCADA só pelo endpoint de orçamento (que exige os valores).
        mudarStatus(id, "ORCADA").andExpect(status().isConflict());
        // Cliente não aprova nem recusa sem orçamento.
        mockMvc.perform(post("/api/encomendas/{token}/aprovar", token).with(csrf())).andExpect(status().isConflict());
        mockMvc.perform(post("/api/encomendas/{token}/recusar", token).with(csrf())).andExpect(status().isConflict());

        // Nada mudou.
        mockMvc.perform(get("/api/admin/encomendas/{id}", id).with(ADMIN))
                .andExpect(jsonPath("$.status").value("SOLICITADA"))
                .andExpect(jsonPath("$.historico", hasSize(1)));
    }

    @Test
    void cancelarEncomendaNaFilaATiraDaFila() throws Exception {
        String token = criarEncomenda("ana@exemplo.com");
        long id = idDaUltimaEncomenda();
        putAdmin("/api/admin/encomendas/" + id + "/orcamento", orcamentoJson("80.00", null, 7));
        mockMvc.perform(post("/api/encomendas/{token}/aprovar", token).with(csrf())).andExpect(status().isOk());
        mudarStatus(id, "SINAL_PAGO").andExpect(status().isOk());

        mudarStatus(id, "CANCELADA").andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/fila").with(ADMIN))
                .andExpect(jsonPath("$.itens", hasSize(0)));
    }

    // ---------- Admin ----------

    @Test
    void estimativaMostraCustoEPrecoSugeridoAoAdmin() throws Exception {
        criarEncomenda("ana@exemplo.com");
        long id = idDaUltimaEncomenda();
        long filamento = criarFilamento("PLA Branco", "100.00", "1000");

        // Configurações padrão: 80 W, kWh 0,90, hora-máquina 1,50, mão de obra 20,00/h, falhas 10%,
        // imposto 6%, taxa 5%, margem 30%. Estimativa: 2 h de impressão, 30 min de montagem, 50 g,
        // embalagem 2,00, componentes 5,00.
        mockMvc.perform(put("/api/admin/encomendas/{id}/estimativa", id).with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(estimativaJson(filamento)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SOLICITADA")) // estimar não muda o status
                .andExpect(jsonPath("$.estimativa.custo.energia").value(0.14))
                .andExpect(jsonPath("$.estimativa.custo.material").value(5.0))
                .andExpect(jsonPath("$.estimativa.custo.horaMaquina").value(3.0))
                .andExpect(jsonPath("$.estimativa.custo.maoDeObra").value(10.0))
                .andExpect(jsonPath("$.estimativa.custo.falhas").value(0.81))
                .andExpect(jsonPath("$.estimativa.custo.total").value(25.95))
                .andExpect(jsonPath("$.estimativa.custo.precoSugerido").value(43.98)); // 25,95 / 0,59
    }

    @Test
    void vitrineInformaOProdutoBasePeloSlug() throws Exception {
        long produto = criarProduto("Vaso canelado", "44.90");
        criarVariante(produto, "Terracota", "VASO-TC");
        publicar(produto);

        mockMvc.perform(formulario("ana@exemplo.com").param("produtoBaseSlug", "vaso-canelado"))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/admin/encomendas/{id}", idDaUltimaEncomenda()).with(ADMIN))
                .andExpect(jsonPath("$.produtoBase.nome").value("Vaso canelado"))
                .andExpect(jsonPath("$.linkAcompanhamento", containsString("/acompanhar.html?token=")));

        mockMvc.perform(formulario("bia@exemplo.com").param("produtoBaseSlug", "nao-existe"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.produtoBaseSlug").value("Produto não encontrado no catálogo."));
    }

    @Test
    void produtoBaseMostraCustoDasVariantesAoAdmin() throws Exception {
        long produto = criarProduto("Plaquinha de pet", "24.90");
        criarVariante(produto, "Branco", "PLACA-BR");
        publicar(produto);

        mockMvc.perform(formulario("ana@exemplo.com").param("produtoBaseId", String.valueOf(produto)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/admin/encomendas/{id}", idDaUltimaEncomenda()).with(ADMIN))
                .andExpect(jsonPath("$.produtoBase.nome").value("Plaquinha de pet"))
                .andExpect(jsonPath("$.variantesProdutoBase[0].sku").value("PLACA-BR"))
                .andExpect(jsonPath("$.variantesProdutoBase[0].custo.total").isNumber());
    }

    @Test
    void listaComFiltroPorStatusENotasInternas() throws Exception {
        criarEncomenda("ana@exemplo.com");
        long primeira = idDaUltimaEncomenda();
        criarEncomenda("bia@exemplo.com");
        mudarStatus(primeira, "EM_ANALISE").andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/encomendas").param("status", "EM_ANALISE").with(ADMIN))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.conteudo[0].id").value((int) primeira));
        // Vários status de uma vez (usado no Início do painel).
        mockMvc.perform(get("/api/admin/encomendas").param("status", "EM_ANALISE", "SOLICITADA").with(ADMIN))
                .andExpect(jsonPath("$.totalElementos").value(2));

        mockMvc.perform(post("/api/admin/encomendas/{id}/notas", primeira).with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"texto\": \"Ligar para confirmar a cor\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.notas[0].texto").value("Ligar para confirmar a cor"))
                .andExpect(jsonPath("$.notas[0].autor").value("admin@teste.local"));
    }

    @Test
    void rotasAdminDeEncomendasExigemLogin() throws Exception {
        mockMvc.perform(get("/api/admin/encomendas")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/admin/encomendas/1/status").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"SINAL_PAGO\"}"))
                .andExpect(status().isUnauthorized());
    }

    // ---------- Apoio ----------

    private MockMultipartHttpServletRequestBuilder formulario(String email) {
        return (MockMultipartHttpServletRequestBuilder) multipart("/api/encomendas")
                .param("nome", "Ana Cliente")
                .param("email", email)
                .param("whatsapp", "(11) 91234-5678")
                .param("descricao", "Um vaso no formato do meu gato")
                .param("personalizacao", "Nome: Mingau")
                .param("corDesejada", "Laranja")
                .param("medidasAproximadas", "15 cm de altura")
                .with(csrf());
    }

    private String criarEncomenda(String email) throws Exception {
        String resposta = mockMvc.perform(formulario(email))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resposta, "$.token");
    }

    /** A listagem do admin vem da mais recente para a mais antiga. */
    private long idDaUltimaEncomenda() throws Exception {
        String lista = mockMvc.perform(get("/api/admin/encomendas").with(ADMIN))
                .andReturn().getResponse().getContentAsString();
        return idDe(lista, "$.conteudo[0].id");
    }

    private org.springframework.test.web.servlet.ResultActions mudarStatus(long id, String status) throws Exception {
        return mockMvc.perform(post("/api/admin/encomendas/{id}/status", id).with(ADMIN).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"" + status + "\"}"));
    }

    private void putAdmin(String url, String json) throws Exception {
        mockMvc.perform(put(url).with(ADMIN).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk());
    }

    private static String estimativaJson(long filamentoId) {
        return """
                {"tempoImpressaoMin": 120, "tempoMontagemMin": 30, "custoEmbalagem": 2.00, "custoComponentes": 5.00,
                 "filamentos": [{"filamentoId": %d, "gramas": 50}]}
                """.formatted(filamentoId);
    }

    private static String orcamentoJson(String valor, String percentualSinal, int prazoDias) {
        return """
                {"valorTotal": %s, "percentualSinal": %s, "prazoDias": %d, "validadeDias": 5,
                 "observacaoCliente": "Fica pronto em %d dias."}
                """.formatted(valor, percentualSinal, prazoDias, prazoDias);
    }

    private static MockMultipartFile png() {
        return new MockMultipartFile("imagens", "referencia.png", "image/png", PNG);
    }

    private static RequestPostProcessor ip(String endereco) {
        return request -> {
            request.setRemoteAddr(endereco);
            return request;
        };
    }
}
