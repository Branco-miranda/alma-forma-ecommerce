package br.com.loja.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Componente comprado pronto (ímã, lâmpada, argola...). */
public record ComponenteRequisicao(

        @NotBlank(message = "O nome do componente é obrigatório.")
        @Size(max = 120, message = "O nome do componente deve ter no máximo 120 caracteres.")
        String nome,

        @NotNull(message = "Informe a quantidade por produto.")
        @DecimalMin(value = "0.00", inclusive = false, message = "A quantidade deve ser maior que zero.")
        @Digits(integer = 8, fraction = 2, message = "A quantidade deve ter no máximo 2 casas decimais.")
        BigDecimal quantidade,

        @NotNull(message = "Informe o custo unitário.")
        @DecimalMin(value = "0.00", message = "O custo unitário não pode ser negativo.")
        @Digits(integer = 10, fraction = 2, message = "O custo unitário deve ter no máximo 2 casas decimais.")
        BigDecimal custoUnitario
) {
}
