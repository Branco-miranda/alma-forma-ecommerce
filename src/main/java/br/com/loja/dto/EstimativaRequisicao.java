package br.com.loja.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

/**
 * Estimativa interna de custo de uma encomenda inteira (não por unidade). O custo é calculado com
 * a mesma fórmula dos produtos do catálogo. Os tempos também alimentam a fila de produção.
 */
public record EstimativaRequisicao(

        @NotNull(message = "Informe o tempo de impressão em minutos.")
        @Min(value = 0, message = "O tempo de impressão não pode ser negativo.")
        Integer tempoImpressaoMin,

        @NotNull(message = "Informe o tempo de montagem em minutos.")
        @Min(value = 0, message = "O tempo de montagem não pode ser negativo.")
        Integer tempoMontagemMin,

        @NotNull(message = "Informe o custo de embalagem.")
        @DecimalMin(value = "0.00", message = "O custo de embalagem não pode ser negativo.")
        @Digits(integer = 10, fraction = 2, message = "O custo de embalagem deve ter no máximo 2 casas decimais.")
        BigDecimal custoEmbalagem,

        @NotNull(message = "Informe o custo dos componentes comprados.")
        @DecimalMin(value = "0.00", message = "O custo dos componentes não pode ser negativo.")
        @Digits(integer = 10, fraction = 2, message = "O custo dos componentes deve ter no máximo 2 casas decimais.")
        BigDecimal custoComponentes,

        List<@Valid @NotNull(message = "Item de filamento vazio.") Filamento> filamentos
) {

    public record Filamento(
            @NotNull(message = "Informe o filamento.") Long filamentoId,
            @NotNull(message = "Informe os gramas.")
            @DecimalMin(value = "0.00", inclusive = false, message = "Os gramas devem ser maiores que zero.")
            @Digits(integer = 8, fraction = 2, message = "Os gramas devem ter no máximo 2 casas decimais.")
            BigDecimal gramas
    ) {
    }
}
