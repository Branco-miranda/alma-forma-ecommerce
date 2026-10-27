package br.com.loja.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Filamento em estoque. O estoque informado aqui substitui o atual (use para cadastrar rolos novos
 * ou corrigir após pesar o rolo); a produção desconta automaticamente.
 */
public record FilamentoRequisicao(

        @NotBlank(message = "O nome do filamento é obrigatório.")
        @Size(max = 120, message = "O nome deve ter no máximo 120 caracteres.")
        String nome,

        @NotBlank(message = "O material é obrigatório (ex.: PLA, PETG).")
        @Size(max = 40, message = "O material deve ter no máximo 40 caracteres.")
        String material,

        @NotBlank(message = "A cor é obrigatória.")
        @Size(max = 60, message = "A cor deve ter no máximo 60 caracteres.")
        String cor,

        @NotNull(message = "Informe o preço por kg.")
        @DecimalMin(value = "0.00", message = "O preço por kg não pode ser negativo.")
        @Digits(integer = 10, fraction = 2, message = "O preço por kg deve ter no máximo 2 casas decimais.")
        BigDecimal precoKg,

        @NotNull(message = "Informe o estoque em gramas.")
        @DecimalMin(value = "0.00", message = "O estoque não pode ser negativo.")
        @Digits(integer = 10, fraction = 2, message = "O estoque deve ter no máximo 2 casas decimais.")
        BigDecimal estoqueGramas,

        // Opcional; vazio usa 250 g.
        @DecimalMin(value = "0.00", message = "O estoque mínimo não pode ser negativo.")
        @Digits(integer = 10, fraction = 2, message = "O estoque mínimo deve ter no máximo 2 casas decimais.")
        BigDecimal estoqueMinimoGramas
) {
}
