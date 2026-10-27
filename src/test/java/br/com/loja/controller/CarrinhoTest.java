package br.com.loja.controller;

import br.com.loja.TesteDeIntegracao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Conferência pública do carrinho: preço e disponibilidade sempre vêm do banco. */
class CarrinhoTest extends TesteDeIntegracao {

    @BeforeEach
    void montarCatalogo() throws Exception {
        long filamento = criarFilamento("PLA Branco", "100.00", "1000");

        long vaso = criarProduto("Vaso canelado", "44.90");
        long peca = adicionarPeca(vaso, "Vaso", 1, 180, "60", "90", "90", "110");
        long comEstoque = criarVariante(vaso, "Terracota", "VASO-TC", peca, filamento);
        criarVariante(vaso, "Branco", "VASO-BR", peca, filamento); // sem estoque
        produzir(comEstoque, 2);
        publicar(vaso);

        long plaquinha = idDe(postAdmin("/api/admin/produtos",
                produtoJson("Plaquinha de pet", "24.90", "SOB_ENCOMENDA", 3, null, 0, "0")), "$.id");
        criarVariante(plaquinha, "Rosa", "PLACA-RS");
        publicar(plaquinha);

        long rascunho = criarProduto("Produto em rascunho", "10.00");
        criarVariante(rascunho, "Branco", "RASC-BR");
    }

    @Test
    void recalculaPrecoETotalPeloBancoIgnorandoPrecoDoNavegador() throws Exception {
        // Um "precoUnitario" adulterado no corpo é simplesmente ignorado.
        String resposta = conferir("""
                {"itens": [{"sku": "VASO-TC", "quantidade": 2, "precoUnitario": 0.01},
                           {"sku": "PLACA-RS", "quantidade": 3}]}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[0].produto").value("Vaso canelado"))
                .andExpect(jsonPath("$.itens[0].precoUnitario").value(44.9))
                .andExpect(jsonPath("$.itens[0].subtotal").value(89.8))
                .andExpect(jsonPath("$.itens[0].disponibilidade").value("EM_ESTOQUE"))
                .andExpect(jsonPath("$.itens[0].disponivel").value(true))
                .andExpect(jsonPath("$.itens[1].disponibilidade").value("SOB_ENCOMENDA"))
                .andExpect(jsonPath("$.itens[1].prazoProducaoDias").value(3))
                .andExpect(jsonPath("$.total").value(164.5)) // 89,80 + 3 × 24,90
                .andExpect(jsonPath("$.quantidadeItens").value(5))
                .andExpect(jsonPath("$.podeFinalizar").value(true))
                .andReturn().getResponse().getContentAsString();

        // Nada de custo nem quantidade em estoque.
        assertThat(resposta).doesNotContain("\"custo", "\"estoque", "\"margem");
    }

    @Test
    void avisaEsgotadoEQuantidadeMaiorQueOEstoqueSemRevelarOEstoque() throws Exception {
        conferir("""
                {"itens": [{"sku": "VASO-BR", "quantidade": 1}, {"sku": "VASO-TC", "quantidade": 5}]}
                """)
                .andExpect(jsonPath("$.itens[0].disponivel").value(false))
                .andExpect(jsonPath("$.itens[0].mensagem").value("Esgotado no momento."))
                .andExpect(jsonPath("$.itens[1].disponivel").value(false))
                .andExpect(jsonPath("$.itens[1].mensagem", containsString("Diminua a quantidade")))
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.podeFinalizar").value(false));
    }

    @Test
    void skuInexistenteOuDeRascunhoNaoEstaDisponivel() throws Exception {
        conferir("""
                {"itens": [{"sku": "NAO-EXISTE", "quantidade": 1}, {"sku": "RASC-BR", "quantidade": 1}]}
                """)
                .andExpect(jsonPath("$.itens", hasSize(2)))
                .andExpect(jsonPath("$.itens[0].disponivel").value(false))
                .andExpect(jsonPath("$.itens[1].disponivel").value(false))
                // Mesma mensagem nos dois casos: não revela que o rascunho existe.
                .andExpect(jsonPath("$.itens[1].mensagem").value("Este produto não está mais disponível."))
                .andExpect(jsonPath("$.itens[1].produto").doesNotExist());
    }

    @Test
    void skuRepetidoViraUmItemSo() throws Exception {
        conferir("""
                {"itens": [{"sku": "PLACA-RS", "quantidade": 1}, {"sku": "PLACA-RS", "quantidade": 2}]}
                """)
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].quantidade").value(3));
    }

    @Test
    void validaQuantidade() throws Exception {
        conferir("""
                {"itens": [{"sku": "PLACA-RS", "quantidade": 0}]}
                """)
                .andExpect(status().isBadRequest());
    }

    @Test
    void conferenciaEPublicaMasExigeCsrf() throws Exception {
        mockMvc.perform(post("/api/carrinho/conferir").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itens\": []}"))
                .andExpect(status().isForbidden());
    }

    private ResultActions conferir(String json) throws Exception {
        // Sem login: é uma rota pública.
        return mockMvc.perform(post("/api/carrinho/conferir").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
