package br.com.loja.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corpo de PUT /api/admin/eu/senha. O tamanho mínimo e o máximo (72 bytes do BCrypt) são conferidos no service. */
public record TrocaSenhaRequisicao(
        @NotBlank(message = "Informe a senha atual.")
        @Size(max = 200, message = "Senha atual inválida.")
        String senhaAtual,

        @NotBlank(message = "Informe a nova senha.")
        @Size(max = 200, message = "A nova senha é longa demais.")
        String novaSenha) {
}
