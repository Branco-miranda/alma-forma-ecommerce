package br.com.loja.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Variante de cor (ex.: "Branco e marrom").
 *
 * @param filamentos o filamento de CADA peça do produto, uma única vez por peça
 */
public record VarianteRequisicao(

        @NotBlank(message = "O nome da variante é obrigatório.")
        @Size(max = 120, message = "O nome da variante deve ter no máximo 120 caracteres.")
        String nome,

        @NotBlank(message = "O SKU é obrigatório.")
        @Size(max = 60, message = "O SKU deve ter no máximo 60 caracteres.")
        @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "O SKU deve ter só letras, números, hífen e sublinhado.")
        String sku,

        List<@Valid @NotNull(message = "Item de filamento vazio.") FilamentoDaPeca> filamentos
) {

    public record FilamentoDaPeca(
            @NotNull(message = "Informe a peça.") Long pecaId,
            @NotNull(message = "Informe o filamento.") Long filamentoId
    ) {
    }
}
