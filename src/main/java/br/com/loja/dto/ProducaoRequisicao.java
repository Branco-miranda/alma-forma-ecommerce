package br.com.loja.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Unidades da variante que ficaram prontas (impressas e montadas). */
public record ProducaoRequisicao(

        @NotNull(message = "Informe a variante.")
        Long varianteId,

        @NotNull(message = "Informe a quantidade produzida.")
        @Min(value = 1, message = "A quantidade deve ser de pelo menos 1.")
        @Max(value = 1000, message = "A quantidade deve ser de no máximo 1000.")
        Integer quantidade
) {
}
