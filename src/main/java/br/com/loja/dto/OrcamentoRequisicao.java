package br.com.loja.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Orçamento enviado ao cliente.
 *
 * @param percentualSinal opcional; vazio usa o sinal padrão das configurações
 * @param validadeDias    por quantos dias o cliente pode aprovar (conta a partir de hoje)
 */
public record OrcamentoRequisicao(

        @NotNull(message = "Informe o valor total.")
        @DecimalMin(value = "0.00", inclusive = false, message = "O valor total deve ser maior que zero.")
        @Digits(integer = 10, fraction = 2, message = "O valor total deve ter no máximo 2 casas decimais.")
        BigDecimal valorTotal,

        @DecimalMin(value = "0.00", inclusive = false, message = "O % de sinal deve ser maior que zero.")
        @DecimalMax(value = "100.00", message = "O % de sinal deve ser no máximo 100.")
        @Digits(integer = 3, fraction = 2, message = "Percentual inválido.")
        BigDecimal percentualSinal,

        @NotNull(message = "Informe o prazo de produção em dias.")
        @Min(value = 1, message = "O prazo deve ser de pelo menos 1 dia.")
        @Max(value = 365, message = "O prazo deve ser de no máximo 365 dias.")
        Integer prazoDias,

        @NotNull(message = "Informe a validade do orçamento em dias.")
        @Min(value = 1, message = "A validade deve ser de pelo menos 1 dia.")
        @Max(value = 90, message = "A validade deve ser de no máximo 90 dias.")
        Integer validadeDias,

        @Size(max = 2000, message = "A observação deve ter no máximo 2000 caracteres.")
        String observacaoCliente
) {
}
