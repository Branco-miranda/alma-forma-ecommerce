package br.com.loja.controller;

import br.com.loja.TesteDeIntegracao;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Dados da empresa nas Configurações do painel, mostrados no rodapé e nas páginas legais (GET /api/loja). */
class DadosEmpresaTest extends TesteDeIntegracao {

    @Test
    void semDadosALojaMostraSoONome() throws Exception {
        mockMvc.perform(get("/api/loja"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Alma Forma"))
                .andExpect(jsonPath("$.cnpj").doesNotExist())
                .andExpect(jsonPath("$.email").doesNotExist());
    }

    @Test
    void adminPreencheEAVitrineMostraFormatado() throws Exception {
        salvar("""
                {"razaoSocial": "Alma Forma Impressões Ltda", "cnpj": "11222333000181",
                 "email": "Contato@AlmaForma.com.br", "whatsapp": "(11) 91234-5678",
                 "endereco": "Rua das Flores, 100 - Centro, São Paulo/SP, 01001-000"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cnpj").value("11.222.333/0001-81"));

        mockMvc.perform(get("/api/loja"))
                .andExpect(jsonPath("$.razaoSocial").value("Alma Forma Impressões Ltda"))
                .andExpect(jsonPath("$.cnpj").value("11.222.333/0001-81"))
                .andExpect(jsonPath("$.email").value("contato@almaforma.com.br"))
                .andExpect(jsonPath("$.whatsapp").value("11912345678"))
                .andExpect(jsonPath("$.endereco").value("Rua das Flores, 100 - Centro, São Paulo/SP, 01001-000"));
    }

    @Test
    void aceitaCnpjAlfanumerico() throws Exception {
        salvar("{\"cnpj\": \"12.ABC.345/01DE-35\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.cnpj").value("12.ABC.345/01DE-35"));
    }

    @Test
    void recusaCnpjWhatsappEEmailInvalidos() throws Exception {
        salvar("{\"cnpj\": \"11.222.333/0001-82\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.cnpj").exists());
        salvar("{\"whatsapp\": \"1234\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.whatsapp").exists());
        salvar("{\"email\": \"nao-e-email\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.email").exists());
    }

    @Test
    void camposVaziosApagamEPrecisaDeLogin() throws Exception {
        salvar("{\"cnpj\": \"11222333000181\", \"email\": \"contato@almaforma.com.br\"}").andExpect(status().isOk());
        salvar("{\"cnpj\": \"\", \"email\": \"\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.cnpj").doesNotExist())
                .andExpect(jsonPath("$.email").doesNotExist());

        mockMvc.perform(put("/api/admin/configuracoes/empresa").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().isUnauthorized());
    }

    private ResultActions salvar(String json) throws Exception {
        return mockMvc.perform(put("/api/admin/configuracoes/empresa").with(ADMIN).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
