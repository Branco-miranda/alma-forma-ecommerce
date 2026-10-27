package br.com.loja.controller;

import br.com.loja.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProdutoTest extends TesteDeIntegracao {

    private static final byte[] PNG_VALIDO = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 0};
    private static final byte[] GIF = {'G', 'I', 'F', '8', '9', 'a', 1, 0, 1, 0, 0, 0};

    // ---------- Criação e validação ----------

    @Test
    void criaProdutoComoRascunhoComSlugGeradoEValoresPadrao() throws Exception {
        mockMvc.perform(post("/api/admin/produtos").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(produtoJson("Vaso Canelado Ação", "44.90", "EM_ESTOQUE", null, null, 5, "3.00")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/admin/produtos/")))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.slug").value("vaso-canelado-acao"))
                .andExpect(jsonPath("$.status").value("RASCUNHO"))
                .andExpect(jsonPath("$.disponibilidade").value("EM_ESTOQUE"))
                .andExpect(jsonPath("$.origemModelo").value("PROPRIO"))
                .andExpect(jsonPath("$.precoVenda").value(44.9))
                .andExpect(jsonPath("$.tempoMontagemMin").value(5))
                .andExpect(jsonPath("$.custoEmbalagem").value(3.0))
                // Os campos da antiga ideia de dropshipping não existem mais.
                .andExpect(jsonPath("$.custo").doesNotExist())
                .andExpect(jsonPath("$.fornecedor").doesNotExist())
                .andExpect(jsonPath("$.avisos", hasSize(1)))
                .andExpect(jsonPath("$.avisos[0]", containsString("variantes de cor")));
    }

    @Test
    void slugRepetidoGeradoAutomaticamenteRecebeSufixo() throws Exception {
        criarProduto("Caneca Térmica", "30.00");

        mockMvc.perform(post("/api/admin/produtos").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(produtoJson("Caneca Térmica", "30.00", "EM_ESTOQUE", null, null, 0, "0")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("caneca-termica-2"));
    }

    @Test
    void validaNomeObrigatorioPrecoPositivoETempoDeMontagem() throws Exception {
        mockMvc.perform(post("/api/admin/produtos").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(produtoJson(" ", "0", "EM_ESTOQUE", null, null, -1, "0")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.nome").value("O nome é obrigatório."))
                .andExpect(jsonPath("$.campos.precoVenda").value("O preço de venda deve ser maior que zero."))
                .andExpect(jsonPath("$.campos.tempoMontagemMin").value("O tempo de montagem não pode ser negativo."));
    }

    @Test
    void sobEncomendaSemPrazoERejeitado() throws Exception {
        mockMvc.perform(post("/api/admin/produtos").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(produtoJson("Abajur", "159.90", "SOB_ENCOMENDA", null, null, 0, "0")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.prazoProducaoDias",
                        containsString("prazo de produção em dias")));

        // Com prazo, o mesmo produto é aceito.
        mockMvc.perform(post("/api/admin/produtos").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(produtoJson("Abajur", "159.90", "SOB_ENCOMENDA", 5, "Testar a lâmpada", 0, "0")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.disponibilidade").value("SOB_ENCOMENDA"))
                .andExpect(jsonPath("$.prazoProducaoDias").value(5))
                .andExpect(jsonPath("$.observacoesPreparo").value("Testar a lâmpada"));
    }

    @Test
    void edicaoNaoPodeTirarOPrazoDeProdutoSobEncomenda() throws Exception {
        long id = idDe(postAdmin("/api/admin/produtos",
                produtoJson("Plaquinha", "24.90", "SOB_ENCOMENDA", 3, null, 0, "0")), "$.id");

        mockMvc.perform(put("/api/admin/produtos/{id}", id).with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(produtoJson("Plaquinha", "24.90", "SOB_ENCOMENDA", null, null, 0, "0")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.prazoProducaoDias").exists());
    }

    @Test
    void buscaDoPainelProcuraNomeSlugESkuSemDiferenciarMaiusculas() throws Exception {
        long caneca = criarProduto("Caneca Térmica", "30.00");
        long vaso = criarProduto("Vaso Canelado", "44.90");
        criarVariante(vaso, "Terracota", "XYZ-777");

        mockMvc.perform(get("/api/admin/produtos").param("busca", "CANECA").with(ADMIN))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.conteudo[0].id").value((int) caneca));
        mockMvc.perform(get("/api/admin/produtos").param("busca", "xyz-7").with(ADMIN))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.conteudo[0].id").value((int) vaso));
        mockMvc.perform(get("/api/admin/produtos").param("busca", "vaso-can").param("status", "PUBLICADO").with(ADMIN))
                .andExpect(jsonPath("$.totalElementos").value(0));
        // "%" é procurado literalmente, não como curinga.
        mockMvc.perform(get("/api/admin/produtos").param("busca", "%").with(ADMIN))
                .andExpect(jsonPath("$.totalElementos").value(0));
    }

    // ---------- Segurança ----------

    @Test
    void rotasAdminSaoNegadasSemLogin() throws Exception {
        for (String rota : new String[]{"/api/admin/produtos", "/api/admin/filamentos", "/api/admin/fila",
                "/api/admin/configuracoes"}) {
            mockMvc.perform(get(rota)).andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/admin/produtos").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(produtoJson("Invasor", "10.00", "EM_ESTOQUE", null, null, 0, "0")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/admin/producao").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"varianteId\": 1, \"quantidade\": 1}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rotaPublicaNaoPermiteEscrita() throws Exception {
        mockMvc.perform(post("/api/produtos").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(produtoJson("Invasor", "10.00", "EM_ESTOQUE", null, null, 0, "0")))
                .andExpect(status().isUnauthorized());
    }

    // ---------- Publicação e vitrine ----------

    @Test
    void publicarSemVarianteERecusado() throws Exception {
        long id = criarProduto("Sem Cor", "10.00");

        mockMvc.perform(post("/api/admin/produtos/{id}/publicar", id).with(ADMIN).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro", containsString("variante")));
    }

    @Test
    void rotaPublicaNaoMostraRascunho() throws Exception {
        criarProduto("Produto Rascunho", "20.00");
        long publicado = criarProduto("Produto Publicado", "40.00");
        criarVariante(publicado, "Branco", "PUB-BR");
        publicar(publicado);

        mockMvc.perform(get("/api/produtos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.conteudo[*].slug", hasItem("produto-publicado")))
                .andExpect(jsonPath("$.conteudo[*].slug", not(hasItem("produto-rascunho"))));

        // Rascunho responde 404, como se não existisse.
        mockMvc.perform(get("/api/produtos/produto-rascunho"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/produtos/produto-publicado"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Produto Publicado"));
    }

    @Test
    void listagemPublicaEPaginada() throws Exception {
        for (int i = 1; i <= 3; i++) {
            long id = criarProduto("Produto " + i, "10.00");
            criarVariante(id, "Branco", "PAG-" + i);
            publicar(id);
        }

        mockMvc.perform(get("/api/produtos").param("pagina", "0").param("tamanho", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo", hasSize(2)))
                .andExpect(jsonPath("$.totalElementos").value(3))
                .andExpect(jsonPath("$.totalPaginas").value(2));
    }

    // ---------- Imagens ----------

    @Test
    void uploadDeTipoInvalidoERejeitado() throws Exception {
        long id = criarProduto("Produto Com Foto", "10.00");
        // GIF disfarçado de PNG (nome e Content-Type mentem): o conteúdo é que manda.
        MockMultipartFile gif = new MockMultipartFile("arquivo", "foto.png", "image/png", GIF);

        mockMvc.perform(multipart("/api/admin/produtos/{id}/imagens", id).file(gif).with(ADMIN).with(csrf()))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.erro", containsString("JPEG, PNG ou WEBP")));
    }

    @Test
    void uploadValidoViraImagemPrincipalEFicaAcessivel() throws Exception {
        long id = criarProduto("Produto Com Foto", "10.00");
        MockMultipartFile png = new MockMultipartFile("arquivo", "qualquer-nome.bin", "application/octet-stream",
                PNG_VALIDO);

        String resposta = mockMvc.perform(multipart("/api/admin/produtos/{id}/imagens", id)
                        .file(png).with(ADMIN).with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imagens", hasSize(1)))
                .andExpect(jsonPath("$.imagens[0].principal").value(true))
                .andExpect(jsonPath("$.imagens[0].url", containsString(".png")))
                .andReturn().getResponse().getContentAsString();

        String url = JsonPath.read(resposta, "$.imagens[0].url");
        mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"));
    }

    @Test
    void trocarERemoverImagemPrincipalMantemSempreUmaPrincipal() throws Exception {
        long id = criarProduto("Produto Com Fotos", "10.00");
        enviarPng(id);
        String resposta = enviarPng(id);
        long primeira = idDe(resposta, "$.imagens[0].id");
        long segunda = idDe(resposta, "$.imagens[1].id");

        mockMvc.perform(put("/api/admin/produtos/{id}/imagens/{img}/principal", id, segunda).with(ADMIN).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imagens[?(@.principal == true)].id", contains((int) segunda)));

        // Removendo a principal, a próxima da ordem assume.
        mockMvc.perform(delete("/api/admin/produtos/{id}/imagens/{img}", id, segunda).with(ADMIN).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imagens", hasSize(1)))
                .andExpect(jsonPath("$.imagens[0].id").value((int) primeira))
                .andExpect(jsonPath("$.imagens[0].principal").value(true));
    }

    // ---------- Exclusão ----------

    @Test
    void excluiProdutoComPecasVariantesComponentesEImagens() throws Exception {
        long filamento = criarFilamento("PLA Branco", "100.00", "1000");
        long id = criarProduto("Produto Completo", "50.00");
        long peca = adicionarPeca(id, "Corpo", 1, 60, "30", "50", "50", "50");
        long variante = criarVariante(id, "Branco", "COMP-BR", peca, filamento);
        postAdmin("/api/admin/produtos/" + id + "/componentes",
                "{\"nome\": \"Ímã\", \"quantidade\": 2, \"custoUnitario\": 0.50}");
        postAdmin("/api/admin/fila", "{\"varianteId\": " + variante + ", \"quantidade\": 1, \"origem\": \"ESTOQUE\"}");
        enviarPng(id);

        mockMvc.perform(delete("/api/admin/produtos/{id}", id).with(ADMIN).with(csrf()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/admin/produtos/{id}", id).with(ADMIN))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/admin/fila").with(ADMIN))
                .andExpect(jsonPath("$.itens", hasSize(0)));
    }

    private String enviarPng(long produtoId) throws Exception {
        MockMultipartFile png = new MockMultipartFile("arquivo", "foto.png", "image/png", PNG_VALIDO);
        return mockMvc.perform(multipart("/api/admin/produtos/{id}/imagens", produtoId)
                        .file(png).with(ADMIN).with(csrf()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }
}
