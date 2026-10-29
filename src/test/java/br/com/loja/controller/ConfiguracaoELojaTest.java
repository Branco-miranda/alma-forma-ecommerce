package br.com.loja.controller;

import br.com.loja.TesteDeIntegracao;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ConfiguracaoELojaTest extends TesteDeIntegracao {

    @Test
    void configuracoesIniciaisVemDaMigracao() throws Exception {
        mockMvc.perform(get("/api/admin/configuracoes").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.potenciaMediaW").value(80.0))
                .andExpect(jsonPath("$.precoKwh").value(0.9))
                .andExpect(jsonPath("$.volumeLarguraMm").value(180.0))
                .andExpect(jsonPath("$.volumeProfundidadeMm").value(180.0))
                .andExpect(jsonPath("$.volumeAlturaMm").value(180.0));
    }

    @Test
    void margemImpostoEComissaoDeAlgumCanalSomandoCemOuMaisSaoRecusados() throws Exception {
        // 60 + 20 = 80: cabe no site (5%), mas não na Shopee (20%).
        mockMvc.perform(put("/api/admin/configuracoes").with(ADMIN).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ComposicaoProdutoTest.configuracaoJson("180", "1.50", "20.00", "10", "20", "60")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.margemAlvo")
                        .value("Margem alvo + imposto + comissão do canal Shopee precisa ficar abaixo de 100%."));
    }

    @Test
    void taxaDasConfiguracoesVirouOCanalSite() throws Exception {
        mockMvc.perform(get("/api/admin/configuracoes").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.percentualTaxa").doesNotExist());
    }

    @Test
    void respostasTrazemContentSecurityPolicy() throws Exception {
        mockMvc.perform(get("/api/loja"))
                .andExpect(header().string("Content-Security-Policy",
                        org.hamcrest.Matchers.containsString("script-src 'self'")))
                .andExpect(header().string("Content-Security-Policy",
                        org.hamcrest.Matchers.containsString("frame-ancestors 'none'")));
    }

    @Test
    void painelEServidoPeloProprioSpring() throws Exception {
        mockMvc.perform(get("/admin/login.html"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", org.hamcrest.Matchers.containsString("default-src 'self'")));
        mockMvc.perform(get("/admin/vendor/tabler-1.6.1/tabler.min.css"))
                .andExpect(status().isOk());
    }

    @Test
    void raizAbreAVitrine() throws Exception {
        // A vitrine ocupa a raiz: o Spring entrega static/index.html (o redirecionamento provisório para o painel saiu).
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl("index.html"));
        for (String pagina : new String[]{"/index.html", "/produtos.html", "/produto.html", "/carrinho.html",
                "/encomenda.html", "/acompanhar.html"}) {
            mockMvc.perform(get(pagina)).andExpect(status().isOk());
        }
    }

    @Test
    void nomeDaLojaEPublico() throws Exception {
        mockMvc.perform(get("/api/loja"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Alma Forma"));
    }
}
