package br.com.loja.controller;

import br.com.loja.TesteDeIntegracao;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.lessThan;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Peças, componentes, variantes e o custo calculado que sai deles. */
class ComposicaoProdutoTest extends TesteDeIntegracao {

    @Test
    void custoComValoresFixosPelaApi() throws Exception {
        // Mesmo cenário do CalculadoraDeCustoTest, agora passando por API e banco.
        mockMvc.perform(put("/api/admin/configuracoes").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(configuracaoJson("180", "2.00", "30.00", "10", "6", "30")))
                .andExpect(status().isOk());
        definirCanalSite("4", "0");
        long branco = criarFilamento("PLA Branco", "100.00", "1000");
        long marrom = criarFilamento("PLA Marrom", "120.00", "1000");
        long produto = idDe(postAdmin("/api/admin/produtos",
                produtoJson("Produto fixo", "50.00", "EM_ESTOQUE", null, null, 20, "3.00")), "$.id");
        long pecaA = adicionarPeca(produto, "A", 2, 45, "10", "10", "10", "10");
        long pecaB = adicionarPeca(produto, "B", 1, 30, "20", "10", "10", "10");
        postAdmin("/api/admin/produtos/" + produto + "/componentes",
                "{\"nome\": \"Ímã\", \"quantidade\": 4, \"custoUnitario\": 0.50}");

        mockMvc.perform(post("/api/admin/produtos/{id}/variantes", produto).with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(varianteJson("Branco e marrom", "FIXO-BM", pecaA, branco, pecaB, marrom)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tempoImpressaoMin").value(120))
                .andExpect(jsonPath("$.variantes[0].custo.energia").value(0.14))
                .andExpect(jsonPath("$.variantes[0].custo.material").value(4.4))
                .andExpect(jsonPath("$.variantes[0].custo.horaMaquina").value(4.0))
                .andExpect(jsonPath("$.variantes[0].custo.maoDeObra").value(10.0))
                .andExpect(jsonPath("$.variantes[0].custo.embalagem").value(3.0))
                .andExpect(jsonPath("$.variantes[0].custo.componentes").value(2.0))
                .andExpect(jsonPath("$.variantes[0].custo.falhas").value(0.85))
                .andExpect(jsonPath("$.variantes[0].custo.total").value(24.39))
                .andExpect(jsonPath("$.variantes[0].custo.precoSugerido").value(40.65))
                .andExpect(jsonPath("$.variantes[0].custo.completo").value(true))
                // Margem: 50,00 - 24,39 = 25,61 (51,22% do preço)
                .andExpect(jsonPath("$.variantes[0].margem.valor").value(25.61))
                .andExpect(jsonPath("$.variantes[0].margem.percentual").value(51.22));
    }

    @Test
    void pecaMaiorQueOVolumeDaImpressoraAvisaMasNaoBloqueia() throws Exception {
        long produto = criarProduto("Luminária grande", "200.00");

        mockMvc.perform(post("/api/admin/produtos/{id}/pecas", produto).with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "Cúpula", "quantidade": 1, "tempoImpressaoMin": 600, "gramas": 200,
                                 "larguraMm": 170, "profundidadeMm": 170, "alturaMm": 200}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pecas[0].cabeNaImpressora").value(false))
                .andExpect(jsonPath("$.avisos", hasItem(containsString("passa do volume de impressão"))));
    }

    @Test
    void volumeDaImpressoraEConfiguravel() throws Exception {
        long produto = criarProduto("Luminária grande", "200.00");
        adicionarPeca(produto, "Cúpula", 1, 600, "200", "170", "170", "200");

        mockMvc.perform(put("/api/admin/configuracoes").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(configuracaoJson("250", "1.50", "20.00", "10", "6", "30")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.volumeAlturaMm").value(250.0));

        mockMvc.perform(get("/api/admin/produtos/{id}", produto).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pecas[0].cabeNaImpressora").value(true));
    }

    @Test
    void cadaProdutoTemNoMaximoTresVariantes() throws Exception {
        long produto = criarProduto("Bandeja", "59.90");
        criarVariante(produto, "Branco", "BAND-1");
        criarVariante(produto, "Preto", "BAND-2");
        criarVariante(produto, "Terracota", "BAND-3");

        mockMvc.perform(post("/api/admin/produtos/{id}/variantes", produto).with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(varianteJson("Rosa", "BAND-4")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro", containsString("no máximo 3")));
    }

    @Test
    void skuRepetidoERecusado() throws Exception {
        long produto1 = criarProduto("Produto 1", "10.00");
        long produto2 = criarProduto("Produto 2", "10.00");
        criarVariante(produto1, "Branco", "SKU-UNICO");

        mockMvc.perform(post("/api/admin/produtos/{id}/variantes", produto2).with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(varianteJson("Branco", "SKU-UNICO")))
                .andExpect(status().isConflict());
    }

    @Test
    void varianteExigeFilamentoDeTodasAsPecas() throws Exception {
        long filamento = criarFilamento("PLA Branco", "100.00", "1000");
        long produto = criarProduto("Vaso", "44.90");
        long vaso = adicionarPeca(produto, "Vaso", 1, 180, "60", "90", "90", "110");
        adicionarPeca(produto, "Prato", 1, 45, "15", "100", "100", "12");

        mockMvc.perform(post("/api/admin/produtos/{id}/variantes", produto).with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(varianteJson("Branco", "VASO-BR", vaso, filamento)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro", containsString("Prato")));
    }

    @Test
    void pecaNovaDepoisDaVarianteDeixaCustoIncompletoComAviso() throws Exception {
        long filamento = criarFilamento("PLA Branco", "100.00", "1000");
        long produto = criarProduto("Vaso", "44.90");
        long vaso = adicionarPeca(produto, "Vaso", 1, 180, "60", "90", "90", "110");
        criarVariante(produto, "Branco", "VASO-BR", vaso, filamento);

        mockMvc.perform(post("/api/admin/produtos/{id}/pecas", produto).with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "Prato", "quantidade": 1, "tempoImpressaoMin": 45, "gramas": 15,
                                 "larguraMm": 100, "profundidadeMm": 100, "alturaMm": 12}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.variantes[0].custo.completo").value(false))
                .andExpect(jsonPath("$.avisos", hasItem(containsString("falta definir o filamento de Prato"))));
    }

    @Test
    void removerPecaUsadaPorVarianteRemoveTambemOFilamentoDaVariante() throws Exception {
        long filamento = criarFilamento("PLA Branco", "100.00", "1000");
        long produto = criarProduto("Vaso", "44.90");
        long vaso = adicionarPeca(produto, "Vaso", 1, 180, "60", "90", "90", "110");
        long prato = adicionarPeca(produto, "Prato", 1, 45, "15", "100", "100", "12");
        criarVariante(produto, "Branco", "VASO-BR", vaso, filamento, prato, filamento);

        mockMvc.perform(delete("/api/admin/produtos/{id}/pecas/{peca}", produto, prato).with(ADMIN).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pecas", hasSize(1)))
                .andExpect(jsonPath("$.variantes[0].filamentos", hasSize(1)))
                .andExpect(jsonPath("$.variantes[0].custo.completo").value(true));
    }

    @Test
    void precoAbaixoDoCustoDaVarianteAvisaMasNaoBloqueia() throws Exception {
        long filamento = criarFilamento("PLA Caro", "500.00", "1000");
        long produto = criarProduto("Barato demais", "5.00");
        long peca = adicionarPeca(produto, "Corpo", 1, 300, "100", "50", "50", "50");

        mockMvc.perform(post("/api/admin/produtos/{id}/variantes", produto).with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(varianteJson("Única", "BARATO-1", peca, filamento)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.variantes[0].margem.valor", lessThan(0.0)))
                .andExpect(jsonPath("$.avisos", hasItem(containsString("prejuízo"))));
    }

    /** A comissão do site (a antiga "% de taxa") fica em PUT /api/admin/canais: ver {@link #definirCanalSite}. */
    static String configuracaoJson(String alturaMm, String horaMaquina, String maoDeObra, String falhas,
                                   String imposto, String margem) {
        return """
                {"potenciaMediaW": 80, "precoKwh": 0.90, "volumeLarguraMm": 180, "volumeProfundidadeMm": 180,
                 "volumeAlturaMm": %s, "valorHoraMaquina": %s, "valorHoraMaoDeObra": %s, "percentualFalhas": %s,
                 "percentualImposto": %s, "margemAlvo": %s, "percentualSinalPadrao": 50,
                 "freteGratisAtivo": false, "freteGratisAcima": 200.00, "preparoProntaEntregaDias": 1,
                 "expiracaoReservaMinutos": 30, "parcelasMaximas": 1, "freteReserva": [
                   {"regiao": "SUDESTE", "valor": 25.00, "prazoDias": 7}, {"regiao": "SUL", "valor": 25.00, "prazoDias": 7},
                   {"regiao": "CENTRO_OESTE", "valor": 25.00, "prazoDias": 7},
                   {"regiao": "NORDESTE", "valor": 25.00, "prazoDias": 7}, {"regiao": "NORTE", "valor": 25.00, "prazoDias": 7}]}
                """.formatted(alturaMm, horaMaquina, maoDeObra, falhas, imposto, margem);
    }

    /** Comissão e taxa fixa do site; Mercado Livre e Shopee ficam com os valores da migração. */
    void definirCanalSite(String comissao, String taxaFixa) throws Exception {
        mockMvc.perform(put("/api/admin/canais").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"canais": [{"canal": "SITE", "comissaoPercentual": %s, "taxaFixa": %s},
                                            {"canal": "MERCADO_LIVRE", "comissaoPercentual": 14, "taxaFixa": 6.50},
                                            {"canal": "SHOPEE", "comissaoPercentual": 20, "taxaFixa": 4.00}],
                                 "estoqueSobEncomenda": 10}
                                """.formatted(comissao, taxaFixa)))
                .andExpect(status().isOk());
    }
}
