package br.com.loja.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Corpo de POST /api/frete/cotar: CEP de destino e itens do carrinho (cada variante pelo SKU, como
 * no resto da vitrine, que não conhece IDs). Peso, medidas e preço saem do banco.
 */
public record CotacaoFreteRequisicao(
        @NotBlank(message = "Informe o CEP.")
        @Pattern(regexp = "^[0-9]{5}-?[0-9]{3}$", message = "CEP inválido. Use 8 números, ex.: 01001-000.")
        String cep,

        @NotEmpty(message = "O carrinho está vazio.")
        @Size(max = 50, message = "O carrinho pode ter no máximo 50 itens.")
        List<CarrinhoRequisicao.@Valid @NotNull(message = "Item vazio.") Item> itens
) {
}
