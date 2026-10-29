package br.com.loja.controller;

import br.com.loja.TesteDeIntegracao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Planilhas CSV para o Bling: layout de produtos com variações e preços por canal. */
class ExportacaoBlingTest extends TesteDeIntegracao {

    private static final byte[] PNG_VALIDO = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 0};

    // Colunas do layout do Bling (0 = A).
    private static final int CODIGO = 1;           // B
    private static final int DESCRICAO = 2;        // C
    private static final int PRECO = 6;            // G
    private static final int SITUACAO = 9;         // J
    private static final int ESTOQUE = 10;         // K
    private static final int PRECO_CUSTO = 11;     // L
    private static final int PESO_BRUTO = 18;      // S
    private static final int LARGURA = 21;         // V
    private static final int ALTURA = 22;          // W
    private static final int PROFUNDIDADE = 23;    // X
    private static final int CODIGO_PAI = 35;      // AJ
    private static final int DESCRICAO_CURTA = 41; // AP
    private static final int CROSS_DOCKING = 42;   // AQ
    private static final int URL_IMAGENS = 43;     // AR

    private long vaso;       // EM_ESTOQUE, R$ 44,90, VASO-TC (2 prontas) e VASO-AR (0)
    private long plaquinha;  // SOB_ENCOMENDA, R$ 24,90, 3 dias, PLACA-RS

    @BeforeEach
    void montarCatalogo() throws Exception {
        long filamento = criarFilamento("PLA Branco", "100.00", "5000");
        vaso = idDe(postAdmin("/api/admin/produtos", produtoJson("Vaso canelado", "44.90", "EM_ESTOQUE", null, null, 0, "0")
                .replace("Descrição de teste", "Vaso \\\"canelado\\\"; lindo\\nSegunda linha")), "$.id");
        long peca = adicionarPeca(vaso, "Vaso", 1, 180, "60", "90", "90", "110");
        produzir(criarVariante(vaso, "Terracota", "VASO-TC", peca, filamento), 2);
        criarVariante(vaso, "Areia: clara; fosca", "VASO-AR", peca, filamento);
        mockMvc.perform(multipart("/api/admin/produtos/{id}/imagens", vaso)
                        .file(new MockMultipartFile("arquivo", "foto.png", "image/png", PNG_VALIDO))
                        .with(ADMIN).with(csrf()))
                .andExpect(status().isCreated());
        publicar(vaso);

        plaquinha = idDe(postAdmin("/api/admin/produtos",
                produtoJson("Plaquinha de pet", "24.90", "SOB_ENCOMENDA", 3, null, 0, "0")), "$.id");
        criarVariante(plaquinha, "Rosa", "PLACA-RS");
        publicar(plaquinha);

        long rascunho = criarProduto("Ainda em rascunho", "10.00");
        criarVariante(rascunho, "Preto", "RASC-PT");
    }

    @Test
    void produtosNoLayoutDoBlingComPaiEVariacoes() throws Exception {
        MockHttpServletResponse resposta = mockMvc.perform(get("/api/admin/exportacao/bling/produtos.csv").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/csv")))
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("Content-Disposition", containsString("bling-produtos-")))
                .andReturn().getResponse();
        List<List<String>> linhas = lerCsv(new String(resposta.getContentAsByteArray(), StandardCharsets.UTF_8));

        List<String> cabecalho = linhas.get(0);
        assertThat(cabecalho).hasSize(59);
        assertThat(cabecalho.get(CODIGO)).isEqualTo("Código");
        assertThat(cabecalho.get(CODIGO_PAI)).isEqualTo("Código Pai");
        assertThat(cabecalho.get(URL_IMAGENS)).isEqualTo("URL Imagens Externas");
        assertThat(cabecalho.get(cabecalho.size() - 1)).isEqualTo("Informações Adicionais");

        // Pai do vaso + 2 variações, pai da plaquinha + 1 variação. O rascunho fica de fora.
        assertThat(linhas).hasSize(1 + 3 + 2);
        assertThat(linhas).allSatisfy(linha -> assertThat(linha).hasSize(59));
        assertThat(linhas).noneMatch(linha -> linha.get(CODIGO).equals("RASC-PT"));

        List<String> pai = linhas.get(1);
        assertThat(pai.get(CODIGO)).isEqualTo("AF-" + vaso);
        assertThat(pai.get(DESCRICAO)).isEqualTo("Vaso canelado");
        assertThat(pai.get(CODIGO_PAI)).isEmpty();
        assertThat(pai.get(PRECO)).isEqualTo("44,90");
        assertThat(pai.get(SITUACAO)).isEqualTo("Ativo");
        assertThat(pai.get(PESO_BRUTO)).isEqualTo("0,300");
        assertThat(pai.get(LARGURA)).isEqualTo("15,0");
        assertThat(pai.get(ALTURA)).isEqualTo("10,0");
        assertThat(pai.get(PROFUNDIDADE)).isEqualTo("20,0");
        assertThat(pai.get(CROSS_DOCKING)).isEqualTo("1"); // preparo da pronta entrega
        // Aspas, ";" e quebra de linha ficam dentro do campo.
        assertThat(pai.get(DESCRICAO_CURTA)).isEqualTo("Vaso \"canelado\"; lindo\nSegunda linha");
        assertThat(pai.get(URL_IMAGENS)).matches("https://loja\\.teste/imagens/produtos/" + vaso + "/[^|]+\\.png");
        // Custo é interno: não vai para o Bling.
        assertThat(pai.get(PRECO_CUSTO)).isEmpty();

        List<String> terracota = linhas.get(2);
        assertThat(terracota.get(CODIGO)).isEqualTo("VASO-TC");
        assertThat(terracota.get(DESCRICAO)).isEqualTo("Cor:Terracota");
        assertThat(terracota.get(CODIGO_PAI)).isEqualTo("AF-" + vaso);
        assertThat(terracota.get(ESTOQUE)).isEqualTo("2");
        assertThat(terracota.get(PRECO)).isEqualTo("44,90");

        List<String> areia = linhas.get(3);
        assertThat(areia.get(DESCRICAO)).isEqualTo("Cor:Areia - clara, fosca"); // ":" e ";" são separadores no Bling
        assertThat(areia.get(ESTOQUE)).isEqualTo("0");

        // Sob encomenda: estoque fixo das configurações e prazo de produção como dias de preparo.
        List<String> placa = linhas.get(5);
        assertThat(placa.get(CODIGO)).isEqualTo("PLACA-RS");
        assertThat(placa.get(CODIGO_PAI)).isEqualTo("AF-" + plaquinha);
        assertThat(placa.get(ESTOQUE)).isEqualTo("10");
        assertThat(placa.get(CROSS_DOCKING)).isEqualTo("3");
    }

    @Test
    void estoqueSobEncomendaVemDasConfiguracoesDosCanais() throws Exception {
        mockMvc.perform(put("/api/admin/canais").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"canais": [{"canal": "SITE", "comissaoPercentual": 5, "taxaFixa": 0},
                                            {"canal": "MERCADO_LIVRE", "comissaoPercentual": 14, "taxaFixa": 6.50},
                                            {"canal": "SHOPEE", "comissaoPercentual": 20, "taxaFixa": 4.00}],
                                 "estoqueSobEncomenda": 25}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estoqueSobEncomenda").value(25));

        List<List<String>> linhas = lerCsv(baixar("/api/admin/exportacao/bling/produtos.csv"));
        assertThat(linhas.get(5).get(ESTOQUE)).isEqualTo("25");
    }

    @Test
    void precosPorCanalComDigitadoESugerido() throws Exception {
        mockMvc.perform(put("/api/admin/produtos/{id}/precos-canal", vaso).with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"precos\": [{\"canal\": \"MERCADO_LIVRE\", \"preco\": 59.90}]}"))
                .andExpect(status().isOk());
        String json = mockMvc.perform(get("/api/admin/produtos/{id}", vaso).with(ADMIN))
                .andReturn().getResponse().getContentAsString();
        String sugeridoShopee = String.format(java.util.Locale.ROOT, "%.2f",
                com.jayway.jsonpath.JsonPath.<Double>read(json, "$.precosCanal[2].preco")).replace('.', ',');

        List<List<String>> linhas = lerCsv(baixar("/api/admin/exportacao/bling/precos-por-canal.csv"));

        assertThat(linhas.get(0)).containsExactly("Código", "Código Pai", "Produto", "Variação", "Preço Site",
                "Preço Mercado Livre", "Mercado Livre", "Preço Shopee", "Shopee");
        assertThat(linhas).hasSize(1 + 3);
        assertThat(linhas.get(1)).containsExactly("VASO-TC", "AF-" + vaso, "Vaso canelado", "Terracota", "44,90",
                "59,90", "digitado", sugeridoShopee, "sugerido");
        assertThat(linhas.get(3).get(0)).isEqualTo("PLACA-RS");
    }

    @Test
    void codigoDoPaiIgualAUmSkuImpedeAExportacao() throws Exception {
        long outro = criarProduto("Outro", "10.00");
        criarVariante(outro, "Branco", "AF-" + vaso);

        mockMvc.perform(get("/api/admin/exportacao/bling/produtos.csv").with(ADMIN))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro", containsString("AF-" + vaso)));
    }

    @Test
    void exportacaoExigeLogin() throws Exception {
        mockMvc.perform(get("/api/admin/exportacao/bling/produtos.csv")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/exportacao/bling/precos-por-canal.csv")).andExpect(status().isUnauthorized());
    }

    // ---------- Apoio ----------

    private String baixar(String url) throws Exception {
        return new String(mockMvc.perform(get(url).with(ADMIN)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    /** Leitor de CSV com ";" e campos entre aspas (aspas dobradas e quebras de linha dentro do campo). */
    private static List<List<String>> lerCsv(String csv) {
        List<List<String>> linhas = new ArrayList<>();
        List<String> linha = new ArrayList<>();
        StringBuilder campo = new StringBuilder();
        boolean entreAspas = false;
        for (int i = 0; i < csv.length(); i++) {
            char c = csv.charAt(i);
            if (entreAspas) {
                if (c == '"' && i + 1 < csv.length() && csv.charAt(i + 1) == '"') {
                    campo.append('"');
                    i++;
                } else if (c == '"') {
                    entreAspas = false;
                } else {
                    campo.append(c);
                }
            } else if (c == '"') {
                entreAspas = true;
            } else if (c == ';') {
                linha.add(campo.toString());
                campo.setLength(0);
            } else if (c == '\n') {
                linha.add(campo.toString());
                campo.setLength(0);
                linhas.add(linha);
                linha = new ArrayList<>();
            } else if (c != '\r') {
                campo.append(c);
            }
        }
        return linhas;
    }
}
