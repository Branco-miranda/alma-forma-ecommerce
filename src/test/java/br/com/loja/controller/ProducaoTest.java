package br.com.loja.controller;

import br.com.loja.TesteDeIntegracao;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Registro de produção, estoque de filamento e fila de produção. */
class ProducaoTest extends TesteDeIntegracao {

    private long branco;
    private long marrom;
    private long produto;
    private long variante;

    /** Produto com peça A (2 × 10 g, branco) e peça B (1 × 20 g, marrom): 20 g de cada por unidade. */
    private void montarProduto(String estoqueBranco, String estoqueMarrom) throws Exception {
        branco = criarFilamento("PLA Branco", "100.00", estoqueBranco);
        marrom = criarFilamento("PLA Marrom", "120.00", estoqueMarrom);
        produto = idDe(postAdmin("/api/admin/produtos",
                produtoJson("Medidor de ração", "34.90", "EM_ESTOQUE", null, null, 10, "1.00")), "$.id");
        long pecaA = adicionarPeca(produto, "A", 2, 45, "10", "50", "50", "10");
        long pecaB = adicionarPeca(produto, "B", 1, 30, "20", "50", "50", "10");
        variante = criarVariante(produto, "Branco e marrom", "MED-BM", pecaA, branco, pecaB, marrom);
    }

    @Test
    void producaoSomaEstoqueEDescontaFilamento() throws Exception {
        montarProduto("1000", "500");

        mockMvc.perform(post("/api/admin/producao").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"varianteId\": " + variante + ", \"quantidade\": 3}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estoque").value(3))
                .andExpect(jsonPath("$.consumo", hasSize(2)))
                .andExpect(jsonPath("$.consumo[0].filamento").value("PLA Branco"))
                .andExpect(jsonPath("$.consumo[0].gramasConsumidos").value(60.0))
                .andExpect(jsonPath("$.consumo[0].estoqueRestanteGramas").value(940.0))
                .andExpect(jsonPath("$.consumo[1].estoqueRestanteGramas").value(440.0));

        mockMvc.perform(get("/api/admin/produtos/{id}", produto).with(ADMIN))
                .andExpect(jsonPath("$.variantes[0].estoque").value(3));
    }

    @Test
    void producaoSemFilamentoSuficienteERecusadaSemAlterarNada() throws Exception {
        montarProduto("1000", "50"); // 3 unidades precisam de 60 g de marrom

        mockMvc.perform(post("/api/admin/producao").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"varianteId\": " + variante + ", \"quantidade\": 3}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro", containsString("Filamento insuficiente")))
                .andExpect(jsonPath("$.faltas", hasSize(1)))
                .andExpect(jsonPath("$.faltas[0].filamento").value("PLA Marrom"))
                .andExpect(jsonPath("$.faltas[0].necessarioGramas").value(60.0))
                .andExpect(jsonPath("$.faltas[0].disponivelGramas").value(50.0));

        // Nada mudou: nem o filamento que sobrava, nem o estoque da variante.
        mockMvc.perform(get("/api/admin/filamentos/{id}", branco).with(ADMIN))
                .andExpect(jsonPath("$.estoqueGramas").value(1000.0));
        mockMvc.perform(get("/api/admin/filamentos/{id}", marrom).with(ADMIN))
                .andExpect(jsonPath("$.estoqueGramas").value(50.0));
        mockMvc.perform(get("/api/admin/produtos/{id}", produto).with(ADMIN))
                .andExpect(jsonPath("$.variantes[0].estoque").value(0));
    }

    @Test
    void filamentoAvisaQuandoFicaAbaixoDoMinimo() throws Exception {
        long padrao = criarFilamento("PLA Rosa", "119.90", "200"); // mínimo padrão: 250 g
        String comMinimoBaixo = postAdmin("/api/admin/filamentos", """
                {"nome": "PLA Preto", "material": "PLA", "cor": "Preto", "precoKg": 99.90,
                 "estoqueGramas": 200, "estoqueMinimoGramas": 100}
                """);

        mockMvc.perform(get("/api/admin/filamentos/{id}", padrao).with(ADMIN))
                .andExpect(jsonPath("$.estoqueMinimoGramas").value(250.0))
                .andExpect(jsonPath("$.abaixoDoMinimo").value(true));
        org.assertj.core.api.Assertions.assertThat((Boolean) com.jayway.jsonpath.JsonPath.read(comMinimoBaixo,
                "$.abaixoDoMinimo")).isFalse();
    }

    @Test
    void naoExcluiFilamentoUsadoPorVariante() throws Exception {
        montarProduto("1000", "500");

        mockMvc.perform(delete("/api/admin/filamentos/{id}", branco).with(ADMIN).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro", containsString("é usado em alguma variante")));
    }

    @Test
    void filaTemOrdemEditavelETempoTotalEstimado() throws Exception {
        montarProduto("1000", "500"); // 1 unidade: 120 min de impressão + 10 min de montagem
        long outroProduto = criarProduto("Chaveiro", "10.00");
        long pecaChaveiro = adicionarPeca(outroProduto, "Chaveiro", 1, 20, "3", "40", "20", "3");
        long chaveiro = criarVariante(outroProduto, "Branco", "CHAV-BR", pecaChaveiro, branco);

        String fila = postAdmin("/api/admin/fila",
                "{\"varianteId\": " + variante + ", \"quantidade\": 2, \"origem\": \"ESTOQUE\"}");
        long item1 = idDe(fila, "$.itens[0].id");
        fila = postAdmin("/api/admin/fila",
                "{\"varianteId\": " + chaveiro + ", \"quantidade\": 3, \"origem\": \"PEDIDO\"}");
        long item2 = idDe(fila, "$.itens[1].id");

        mockMvc.perform(get("/api/admin/fila").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(2)))
                .andExpect(jsonPath("$.itens[0].sku").value("MED-BM"))
                .andExpect(jsonPath("$.itens[0].tempoImpressaoMin").value(240))   // 2 × 120
                .andExpect(jsonPath("$.itens[0].tempoMontagemMin").value(20))     // 2 × 10
                .andExpect(jsonPath("$.itens[1].origem").value("PEDIDO"))
                .andExpect(jsonPath("$.itens[1].tempoImpressaoMin").value(60))    // 3 × 20
                .andExpect(jsonPath("$.tempoImpressaoTotalMin").value(300))
                .andExpect(jsonPath("$.tempoMontagemTotalMin").value(20))
                .andExpect(jsonPath("$.tempoTotalMin").value(320));

        mockMvc.perform(put("/api/admin/fila/ordem").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemIds\": [" + item2 + ", " + item1 + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[0].sku").value("CHAV-BR"))
                .andExpect(jsonPath("$.itens[0].posicao").value(0))
                .andExpect(jsonPath("$.itens[1].sku").value("MED-BM"));

        mockMvc.perform(delete("/api/admin/fila/{id}", item2).with(ADMIN).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].posicao").value(0))
                .andExpect(jsonPath("$.tempoTotalMin").value(260));
    }
}
