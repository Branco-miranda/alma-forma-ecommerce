package br.com.loja.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

/**
 * Corpo de PUT /api/admin/configuracoes/empresa. Tudo opcional (vazio apaga); CNPJ e WhatsApp são
 * conferidos no service. Aparecem no rodapé e nas páginas legais da vitrine.
 */
public record DadosEmpresaRequisicao(
        @Size(max = 150, message = "A razão social pode ter no máximo 150 caracteres.")
        String razaoSocial,

        @Size(max = 20, message = "CNPJ inválido.")
        String cnpj,

        @Email(message = "E-mail inválido.")
        @Size(max = 254, message = "E-mail longo demais.")
        String email,

        @Size(max = 20, message = "WhatsApp inválido.")
        String whatsapp,

        @Size(max = 300, message = "O endereço pode ter no máximo 300 caracteres.")
        String endereco) {
}
