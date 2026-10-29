package br.com.loja.controller;

import br.com.loja.TesteDeIntegracao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Canais de venda: comissão e taxa configuráveis, preço por canal e margem real de cada variante. */
class CanaisDeVendaTest extends TesteDeIntegracao {

    /** Mesmo cenário do CalculadoraDeCustoTest: custo de R$ 24,39 por unidade, preço no site R$ 50,00. */
    private long produto;

    @BeforeEach
    void montarProduto() throws Exception {
        mockMvc.perform(put("/api/admin/configuracoes").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ComposicaoProdutoTest.configuracaoJson("180", "2.00", "30.00", "10", "6", "30")))
                .andExpect(status().isOk());
        definirCanais("4", "0", "14", "6.50", "20", "4.00", 10).andExpect(status().isOk());

        long branco = criarFilamento("PLA Branco", "100.00", "1000");
        long marrom = criarFilamento("PLA Marrom", "120.00", "1000");
        produto = idDe(postAdmin("/api/admin/produtos",
                produtoJson("Produto fixo", "50.00", "EM_ESTOQUE", null, null, 20, "3.00")), "$.id");
        long pecaA = adicionarPeca(produto, "A", 2, 45, "10", "10", "10", "10");
        long pecaB = adicionarPeca(produto, "B", 1, 30, "20", "10", "10", "10");
        postAdmin("/api/admin/produtos/" + produto + "/componentes",
                "{\"nome\": \"Ímã\", \"quantidade\": 4, \"custoUnitario\": 0.50}");
        criarVariante(produto, "Branco e marrom", "FIXO-BM", pecaA, branco, pecaB, marrom);
    }

    // ---------- Configuração dos canais ----------

    @Test
    void listaOsTresCanaisNaOrdem() throws Exception {
        definirCanais("5", "0", "14", "6.50", "20", "4.00", 10).andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/canais").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canais", hasSize(3)))
                .andExpect(jsonPath("$.canais[0].canal").value("SITE"))
                .andExpect(jsonPath("$.canais[0].nome").value("Site"))
                .andExpect(jsonPath("$.canais[0].comissaoPercentual").value(5.0))
                .andExpect(jsonPath("$.canais[1].canal").value("MERCADO_LIVRE"))
                .andExpect(jsonPath("$.canais[1].taxaFixa").value(6.5))
                .andExpect(jsonPath("$.canais[2].canal").value("SHOPEE"))
                .andExpect(jsonPath("$.estoqueSobEncomenda").value(10));
    }

    @Test
    void colunaDaTaxaSaiuDasConfiguracoes() {
        // A V11 copia o percentual_taxa para o canal Site e apaga a coluna.
        Integer colunas = jdbcTemplate.queryForObject("""
                select count(*) from information_schema.columns
                 where table_name = 'configuracoes' and column_name = 'percentual_taxa'""", Integer.class);
        org.assertj.core.api.Assertions.assertThat(colunas).isZero();
    }

    @Test
    void comissaoQueEstouraOsCemPorCentoERecusadaNoCampoDoCanal() throws Exception {
        // Margem 30 + imposto 6 + 64 = 100.
        definirCanais("4", "0", "64", "6.50", "20", "4.00", 10)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos['canais[1].comissaoPercentual']")
                        .value("Margem alvo + imposto + comissão do canal Mercado Livre precisa ficar abaixo de 100%."));
    }

    @Test
    void canalRepetidoOuFaltandoERecusado() throws Exception {
        mockMvc.perform(put("/api/admin/canais").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"canais": [{"canal": "SITE", "comissaoPercentual": 5, "taxaFixa": 0},
                                            {"canal": "SITE", "comissaoPercentual": 5, "taxaFixa": 0},
                                            {"canal": "SHOPEE", "comissaoPercentual": 20, "taxaFixa": 4}],
                                 "estoqueSobEncomenda": 10}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.canais").exists());
    }

    @Test
    void canaisExigemLogin() throws Exception {
        mockMvc.perform(get("/api/admin/canais")).andExpect(status().isUnauthorized());
    }

    // ---------- Preço e margem real por canal ----------

    @Test
    void mostraAMargemRealDeCadaCanal() throws Exception {
        definirPrecos("{\"canal\": \"MERCADO_LIVRE\", \"preco\": 60.00}").andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/produtos/{id}", produto).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.precosCanal", hasSize(3)))
                .andExpect(jsonPath("$.precosCanal[0].preco").value(50.0))
                .andExpect(jsonPath("$.precosCanal[1].preco").value(60.0))
                .andExpect(jsonPath("$.precosCanal[1].digitado").value(true))
                // Shopee sem preço digitado: (24,39 + 4,00) / (1 - 0,30 - 0,06 - 0,20) = 64,52
                .andExpect(jsonPath("$.precosCanal[2].preco").value(64.52))
                .andExpect(jsonPath("$.precosCanal[2].digitado").value(false))
                // Site: 50 - 2,00 (4%) - 0 - 3,00 (6%) = 45,00; margem 45,00 - 24,39 = 20,61
                .andExpect(jsonPath("$.variantes[0].canais[0].canal").value("SITE"))
                .andExpect(jsonPath("$.variantes[0].canais[0].comissao").value(2.0))
                .andExpect(jsonPath("$.variantes[0].canais[0].imposto").value(3.0))
                .andExpect(jsonPath("$.variantes[0].canais[0].recebido").value(45.0))
                .andExpect(jsonPath("$.variantes[0].canais[0].margem.valor").value(20.61))
                .andExpect(jsonPath("$.variantes[0].canais[0].margem.percentual").value(41.22))
                // A margem antiga (preço - custo) continua igual.
                .andExpect(jsonPath("$.variantes[0].margem.valor").value(25.61))
                // Mercado Livre: 60 - 8,40 - 6,50 - 3,60 = 41,50; margem 17,11 (28,52%)
                .andExpect(jsonPath("$.variantes[0].canais[1].comissao").value(8.4))
                .andExpect(jsonPath("$.variantes[0].canais[1].taxaFixa").value(6.5))
                .andExpect(jsonPath("$.variantes[0].canais[1].margem.valor").value(17.11))
                .andExpect(jsonPath("$.variantes[0].canais[1].margem.percentual").value(28.52))
                .andExpect(jsonPath("$.variantes[0].canais[1].precoSugerido").value(61.78))
                .andExpect(jsonPath("$.variantes[0].canais[1].precoDigitado").value(true))
                // Shopee no sugerido: margem real na margem alvo (30%, com o arredondamento).
                .andExpect(jsonPath("$.variantes[0].canais[2].margem.percentual").value(30.01))
                .andExpect(jsonPath("$.variantes[0].canais[2].precoDigitado").value(false));
    }

    @Test
    void taxaFixaDoSiteEntraNoPrecoSugeridoDoProduto() throws Exception {
        definirCanais("4", "1.00", "14", "6.50", "20", "4.00", 10).andExpect(status().isOk());

        // (24,39 + 1,00) / (1 - 0,30 - 0,06 - 0,04) = 42,32
        mockMvc.perform(get("/api/admin/produtos/{id}", produto).with(ADMIN))
                .andExpect(jsonPath("$.variantes[0].custo.precoSugerido").value(42.32));
    }

    @Test
    void semPrecoDigitadoValeOMaiorSugeridoEntreAsVariantes() throws Exception {
        long caro = criarFilamento("PLA Caro", "300.00", "1000");
        long pecaA = idDe(mockMvc.perform(get("/api/admin/produtos/{id}", produto).with(ADMIN))
                .andReturn().getResponse().getContentAsString(), "$.pecas[0].id");
        long pecaB = idDe(mockMvc.perform(get("/api/admin/produtos/{id}", produto).with(ADMIN))
                .andReturn().getResponse().getContentAsString(), "$.pecas[1].id");
        criarVariante(produto, "Caro", "FIXO-CARO", pecaA, caro, pecaB, caro);

        String json = mockMvc.perform(get("/api/admin/produtos/{id}", produto).with(ADMIN))
                .andReturn().getResponse().getContentAsString();
        double sugeridoCaro = com.jayway.jsonpath.JsonPath.<Double>read(json, "$.variantes[1].canais[1].precoSugerido");
        mockMvc.perform(get("/api/admin/produtos/{id}", produto).with(ADMIN))
                .andExpect(jsonPath("$.precosCanal[1].preco").value(sugeridoCaro))
                // As duas variantes usam o mesmo preço do produto no canal.
                .andExpect(jsonPath("$.variantes[0].canais[1].preco").value(sugeridoCaro));
    }

    @Test
    void margemRealNegativaNumCanalAvisa() throws Exception {
        definirPrecos("{\"canal\": \"MERCADO_LIVRE\", \"preco\": 30.00}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.variantes[0].canais[1].margem.valor").value(-6.89)) // 30 - 4,20 - 6,50 - 1,80 - 24,39
                .andExpect(jsonPath("$.avisos", hasItem(containsString("no canal Mercado Livre"))))
                .andExpect(jsonPath("$.avisos", not(hasItem(containsString("no canal Site")))));
    }

    @Test
    void precoVazioVoltaAoSugeridoESitePrecisaDaAbaDados() throws Exception {
        definirPrecos("{\"canal\": \"MERCADO_LIVRE\", \"preco\": 60.00}").andExpect(status().isOk());
        definirPrecos("{\"canal\": \"MERCADO_LIVRE\", \"preco\": null}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.precosCanal[1].digitado").value(false))
                .andExpect(jsonPath("$.precosCanal[1].preco").value(61.78));

        definirPrecos("{\"canal\": \"SITE\", \"preco\": 55.00}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos['precos[0].canal']", containsString("aba Dados")));
        definirPrecos("{\"canal\": \"SHOPEE\", \"preco\": 70.00}, {\"canal\": \"SHOPEE\", \"preco\": 71.00}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos['precos[1].canal']", containsString("mais de uma vez")));
        definirPrecos("{\"canal\": \"SHOPEE\", \"preco\": 0}").andExpect(status().isBadRequest());
    }

    @Test
    void precoDoCanalNaoApareceNaVitrine() throws Exception {
        definirPrecos("{\"canal\": \"MERCADO_LIVRE\", \"preco\": 60.00}").andExpect(status().isOk());
        publicar(produto);

        mockMvc.perform(get("/api/produtos/produto-fixo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.precosCanal").doesNotExist())
                .andExpect(jsonPath("$.variantes[0].canais").doesNotExist())
                .andExpect(jsonPath("$.variantes[0].custo").doesNotExist());
    }

    // ---------- Apoio ----------

    private ResultActions definirCanais(String site, String taxaSite, String ml, String taxaMl, String shopee,
                                        String taxaShopee, int estoqueSobEncomenda) throws Exception {
        return mockMvc.perform(put("/api/admin/canais").with(ADMIN).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"canais": [{"canal": "SITE", "comissaoPercentual": %s, "taxaFixa": %s},
                                    {"canal": "MERCADO_LIVRE", "comissaoPercentual": %s, "taxaFixa": %s},
                                    {"canal": "SHOPEE", "comissaoPercentual": %s, "taxaFixa": %s}],
                         "estoqueSobEncomenda": %d}
                        """.formatted(site, taxaSite, ml, taxaMl, shopee, taxaShopee, estoqueSobEncomenda)));
    }

    private ResultActions definirPrecos(String itens) throws Exception {
        return mockMvc.perform(put("/api/admin/produtos/{id}/precos-canal", produto).with(ADMIN).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"precos\": [" + itens + "]}"));
    }
}
