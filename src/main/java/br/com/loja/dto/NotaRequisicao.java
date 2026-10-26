package br.com.loja.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Nota interna sobre uma encomenda. */
public record NotaRequisicao(

        @NotBlank(message = "Escreva a nota.")
        @Size(max = 5000, message = "A nota deve ter no máximo 5000 caracteres.")
        String texto
) {
}
