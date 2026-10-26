package br.com.loja.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/** IDs de todos os itens da fila, na nova ordem desejada. */
public record OrdemFilaRequisicao(
        @NotEmpty(message = "Informe os IDs dos itens na ordem desejada.")
        List<Long> itemIds
) {
}
