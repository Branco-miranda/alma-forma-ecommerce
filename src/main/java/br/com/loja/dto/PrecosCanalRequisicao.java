package br.com.loja.dto;

import br.com.loja.model.Canal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * Corpo de PUT /api/admin/produtos/{id}/precos-canal. Substitui todos os preços dos marketplaces: canal
 * fora da lista (ou com preço vazio) passa a usar o preço sugerido. O preço do site é o preço de venda.
 */
public record PrecosCanalRequisicao(
        @NotNull(message = "Informe os preços.")
        @Size(max = 3, message = "Informe no máximo um preço por canal.")
        List<@Valid @NotNull(message = "Linha vazia.") Item> precos
) {

    public record Item(
            @NotNull(message = "Informe o canal.")
            Canal canal,

            @DecimalMin(value = "0.00", inclusive = false, message = "O preço deve ser maior que zero.")
            @Digits(integer = 10, fraction = 2, message = "O preço deve ter no máximo 2 casas decimais.")
            BigDecimal preco
    ) {
    }
}
