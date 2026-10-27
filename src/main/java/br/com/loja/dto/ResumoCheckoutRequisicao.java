package br.com.loja.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Itens do carrinho (só SKU e quantidade) para calcular frete, total e data estimada no checkout. */
public record ResumoCheckoutRequisicao(
        @NotEmpty(message = "O carrinho está vazio.")
        @Size(max = 50, message = "O carrinho pode ter no máximo 50 itens.")
        List<CarrinhoRequisicao.@Valid @NotNull(message = "Item vazio.") Item> itens
) {
}
