package br.com.loja.controller;

import br.com.loja.TesteDeIntegracao;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** O que a API pública pode e não pode mostrar (regra do CLAUDE.md). */
class VitrinePublicaTest extends TesteDeIntegracao {

    /** Nomes de campos internos que nunca podem aparecer no JSON público. */
    private static final String[] CAMPOS_INTERNOS = {"\"custo", "\"margem", "\"observacoes", "\"estoque",
            "\"origemModelo", "\"tipoLicenca", "\"linkModelo", "\"creditoAutor", "\"pecas", "\"filamentos",
            "\"componentes"};

    @Test
    void apiPublicaNaoExpoeCustoObservacoesNemEstoqueDeSobEncomenda() throws Exception {
        long filamento = criarFilamento("PLA Branco", "100.00", "1000");
        long produto = idDe(postAdmin("/api/admin/produtos", produtoJson("Plaquinha de pet", "24.90",
                "SOB_ENCOMENDA", 3, "Segredo interno de preparo", 5, "1.00")), "$.id");
        long peca = adicionarPeca(produto, "Placa", 1, 30, "6", "60", "30", "4");
        long variante = criarVariante(produto, "Branco", "PLACA-BR", peca, filamento);
        produzir(variante, 2); // há estoque, mas ele não pode aparecer
        publicar(produto);

        String detalhe = mockMvc.perform(get("/api/produtos/plaquinha-de-pet"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disponibilidade").value("SOB_ENCOMENDA"))
                .andExpect(jsonPath("$.prazoProducaoDias").value(3))
                .andExpect(jsonPath("$.variantes[0].nome").value("Branco"))
                .andExpect(jsonPath("$.variantes[0].sku").value("PLACA-BR"))
                .andExpect(jsonPath("$.variantes[0].disponivel").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        String lista = mockMvc.perform(get("/api/produtos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo[0].prazoProducaoDias").value(3))
                .andReturn().getResponse().getContentAsString();

        for (String json : new String[]{detalhe, lista}) {
            assertThat(json).doesNotContain(CAMPOS_INTERNOS).doesNotContain("Segredo interno");
        }
    }

    @Test
    void buscaPublicaPorNomeSoMostraPublicados() throws Exception {
        long vaso = criarProduto("Vaso canelado", "44.90");
        criarVariante(vaso, "Terracota", "VASO-TC");
        publicar(vaso);
        criarProduto("Vaso em rascunho", "10.00");

        mockMvc.perform(get("/api/produtos").param("busca", "VASO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.conteudo[0].nome").value("Vaso canelado"));
        mockMvc.perform(get("/api/produtos").param("busca", "abajur"))
                .andExpect(jsonPath("$.totalElementos").value(0));
    }

    @Test
    void emEstoqueMostraSoDisponivelOuEsgotadoSemQuantidade() throws Exception {
        long filamento = criarFilamento("PLA Branco", "100.00", "1000");
        long produto = criarProduto("Vaso canelado", "44.90");
        long peca = adicionarPeca(produto, "Vaso", 1, 180, "60", "90", "90", "110");
        long comEstoque = criarVariante(produto, "Branco", "VASO-BR", peca, filamento);
        criarVariante(produto, "Branco 2", "VASO-BR2", peca, filamento);
        produzir(comEstoque, 3);
        publicar(produto);

        String detalhe = mockMvc.perform(get("/api/produtos/vaso-canelado"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disponibilidade").value("EM_ESTOQUE"))
                .andExpect(jsonPath("$.prazoProducaoDias").doesNotExist())
                .andExpect(jsonPath("$.variantes[0].disponivel").value(true))
                .andExpect(jsonPath("$.variantes[1].disponivel").value(false))
                .andReturn().getResponse().getContentAsString();

        assertThat(detalhe).doesNotContain(CAMPOS_INTERNOS);
    }
}
