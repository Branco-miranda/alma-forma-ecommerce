package br.com.loja.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corpo de POST /api/admin/privacidade/anonimizar. */
public record AnonimizacaoRequisicao(
        @NotBlank(message = "Informe o e-mail do cliente.")
        @Email(message = "E-mail inválido.")
        @Size(max = 254, message = "E-mail longo demais.")
        String email) {
}
