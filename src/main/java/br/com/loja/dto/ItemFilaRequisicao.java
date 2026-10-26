package br.com.loja.dto;

import br.com.loja.model.OrigemItemFila;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Novo item da fila de produção; entra no fim da fila. */
public record ItemFilaRequisicao(

        @NotNull(message = "Informe a variante.")
        Long varianteId,

        @NotNull(message = "Informe a quantidade.")
        @Min(value = 1, message = "A quantidade deve ser de pelo menos 1.")
        @Max(value = 1000, message = "A quantidade deve ser de no máximo 1000.")
        Integer quantidade,

        @NotNull(message = "Informe a origem: ESTOQUE, ENCOMENDA ou PEDIDO.")
        OrigemItemFila origem
) {
}
