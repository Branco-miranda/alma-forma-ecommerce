package br.com.loja.controller;

import br.com.loja.ConfiguracaoDeTeste;
import br.com.loja.TesteDeIntegracao;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Estoque por SKU no painel, para conferir o site com o Bling e os marketplaces. */
class EstoquePorSkuTest extends TesteDeIntegracao {

    @BeforeEach
    void montarCatalogo() throws Exception {
        long filamento = criarFilamento("PLA Branco", "100.00", "5000");
        long vaso = criarProduto("Vaso canelado", "44.90");
        long peca = adicionarPeca(vaso, "Vaso", 1, 180, "60", "90", "90", "110");
        produzir(criarVariante(vaso, "Terracota", "VASO-TC", peca, filamento), 3);
        criarVariante(vaso, "Areia", "VASO-AR", peca, filamento);
        publicar(vaso);

        long plaquinha = idDe(postAdmin("/api/admin/produtos",
                produtoJson("Plaquinha de pet", "24.90", "SOB_ENCOMENDA", 5, null, 0, "0")), "$.id");
        criarVariante(plaquinha, "Rosa", "PLACA-RS");
        publicar(plaquinha);

        long rascunho = criarProduto("Bandeja", "30.00");
        criarVariante(rascunho, "Preta", "BAND-PT");
    }

    @Test
    void listaCadaSkuEmOrdemComOQueVaiParaOsCanais() throws Exception {
        mockMvc.perform(get("/api/admin/estoque").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].sku").value("BAND-PT"))
                .andExpect(jsonPath("$[0].status").value("RASCUNHO"))
                .andExpect(jsonPath("$[1].sku").value("PLACA-RS"))
                .andExpect(jsonPath("$[1].disponibilidade").value("SOB_ENCOMENDA"))
                .andExpect(jsonPath("$[1].estoque").value(0))
                .andExpect(jsonPath("$[1].estoqueCanais").value(10))
                .andExpect(jsonPath("$[1].diasPreparo").value(5))
                .andExpect(jsonPath("$[2].sku").value("VASO-AR"))
                .andExpect(jsonPath("$[2].estoqueCanais").value(0))
                .andExpect(jsonPath("$[3].sku").value("VASO-TC"))
                .andExpect(jsonPath("$[3].produto").value("Vaso canelado"))
                .andExpect(jsonPath("$[3].variante").value("Terracota"))
                .andExpect(jsonPath("$[3].estoque").value(3))
                .andExpect(jsonPath("$[3].reservado").value(0))
                .andExpect(jsonPath("$[3].fisico").value(3))
                .andExpect(jsonPath("$[3].estoqueCanais").value(3))
                .andExpect(jsonPath("$[3].diasPreparo").value(1));
    }

    @Test
    void pedidoDoSiteReservaEMostraOFisico() throws Exception {
        criarPedido("[{\"sku\": \"VASO-TC\", \"quantidade\": 2}]");

        mockMvc.perform(get("/api/admin/estoque").with(ADMIN).param("busca", "vaso-tc"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].estoque").value(1))
                .andExpect(jsonPath("$[0].reservado").value(2))
                .andExpect(jsonPath("$[0].fisico").value(3))
                .andExpect(jsonPath("$[0].estoqueCanais").value(1));
    }

    @Test
    void pedidoCanceladoDevolveAReserva() throws Exception {
        criarPedido("[{\"sku\": \"VASO-TC\", \"quantidade\": 2}]");
        long pedidoId = ((Number) JsonPath.read(mockMvc.perform(get("/api/admin/pedidos").with(ADMIN))
                .andReturn().getResponse().getContentAsString(), "$.conteudo[0].id")).longValue();
        mockMvc.perform(post("/api/admin/pedidos/{id}/status", pedidoId).with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"CANCELADO\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/estoque").with(ADMIN).param("busca", "VASO-TC"))
                .andExpect(jsonPath("$[0].estoque").value(3))
                .andExpect(jsonPath("$[0].reservado").value(0));
    }

    @Test
    void filtraPorStatusEBuscaNoNomeDoProduto() throws Exception {
        mockMvc.perform(get("/api/admin/estoque").with(ADMIN).param("status", "PUBLICADO"))
                .andExpect(jsonPath("$", hasSize(3)));
        mockMvc.perform(get("/api/admin/estoque").with(ADMIN).param("busca", "plaquinha"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].sku").value("PLACA-RS"));
        // "_" é procurado literalmente, e não como curinga.
        mockMvc.perform(get("/api/admin/estoque").with(ADMIN).param("busca", "VASO_TC"))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void estoqueExigeLogin() throws Exception {
        mockMvc.perform(get("/api/admin/estoque")).andExpect(status().isUnauthorized());
    }

    private String criarPedido(String itensJson) throws Exception {
        return mockMvc.perform(post("/api/pedidos").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"itens": %s,
                                 "cliente": {"nome": "Ana Cliente", "email": "ana@exemplo.com", "whatsapp": "(11) 91234-5678"},
                                 "endereco": {"cep": "%s", "logradouro": "Rua das Flores", "numero": "100",
                                              "bairro": "Centro", "cidade": "São Paulo", "uf": "SP"},
                                 "freteOpcao": "me-1", "metodoPagamento": "PIX"}
                                """.formatted(itensJson, ConfiguracaoDeTeste.CEP_SE)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }
}
