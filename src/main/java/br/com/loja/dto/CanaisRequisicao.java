package br.com.loja.dto;

import br.com.loja.model.Canal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/** Corpo de PUT /api/admin/canais: comissão e taxa de cada canal (os 3, conferidos no ConfiguracaoService). */
public record CanaisRequisicao(

        @NotNull(message = "Informe os canais.")
        @Size(min = 3, max = 3, message = "Informe comissão e taxa dos 3 canais.")
        List<@Valid @NotNull(message = "Linha vazia.") CanalItem> canais,

        @NotNull(message = "Informe o estoque enviado aos canais para itens sob encomenda.")
        @Min(value = 0, message = "O estoque não pode ser negativo.")
        @Max(value = 9999, message = "O estoque deve ser de no máximo 9999.")
        Integer estoqueSobEncomenda
) {

    public record CanalItem(
            @NotNull(message = "Informe o canal.")
            Canal canal,

            @NotNull(message = "Informe a comissão.")
            @DecimalMin(value = "0.00", message = "A comissão não pode ser negativa.")
            @DecimalMax(value = "99.99", message = "A comissão deve ser menor que 100%.")
            @Digits(integer = 2, fraction = 2, message = "Percentual inválido.")
            BigDecimal comissaoPercentual,

            @NotNull(message = "Informe a taxa fixa (0 se não houver).")
            @DecimalMin(value = "0.00", message = "A taxa fixa não pode ser negativa.")
            @Digits(integer = 10, fraction = 2, message = "A taxa fixa deve ter no máximo 2 casas decimais.")
            BigDecimal taxaFixa
    ) {
    }
}
