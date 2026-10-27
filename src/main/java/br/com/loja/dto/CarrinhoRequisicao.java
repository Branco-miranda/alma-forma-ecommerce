package br.com.loja.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Carrinho guardado no navegador, enviado para o servidor conferir. Propositalmente SÓ SKU e
 * quantidade: preço e disponibilidade vêm sempre do banco, nunca do navegador.
 */
public record CarrinhoRequisicao(

        @NotNull(message = "Informe os itens do carrinho.")
        @Size(max = 50, message = "O carrinho pode ter no máximo 50 itens.")
        List<@Valid @NotNull(message = "Item vazio.") Item> itens
) {

    public record Item(
            @NotBlank(message = "Informe o SKU.")
            @Size(max = 60, message = "SKU inválido.")
            String sku,

            @NotNull(message = "Informe a quantidade.")
            @Min(value = 1, message = "A quantidade mínima é 1.")
            @Max(value = 99, message = "A quantidade máxima é 99.")
            Integer quantidade
    ) {
    }
}
