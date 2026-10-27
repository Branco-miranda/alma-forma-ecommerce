package br.com.loja.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Corpo de PUT /api/admin/configuracoes. Percentuais de 0 a 100 (10 = 10%). */
public record ConfiguracaoRequisicao(

        @NotNull(message = "Informe a potência média em W.")
        @DecimalMin(value = "0.00", inclusive = false, message = "A potência deve ser maior que zero.")
        @Digits(integer = 6, fraction = 2, message = "Potência inválida.")
        BigDecimal potenciaMediaW,

        @NotNull(message = "Informe o preço do kWh.")
        @DecimalMin(value = "0.00", message = "O preço do kWh não pode ser negativo.")
        @Digits(integer = 10, fraction = 2, message = "O preço do kWh deve ter no máximo 2 casas decimais.")
        BigDecimal precoKwh,

        @NotNull(message = "Informe a largura do volume de impressão.")
        @DecimalMin(value = "0.00", inclusive = false, message = "A largura deve ser maior que zero.")
        @Digits(integer = 5, fraction = 2, message = "Largura inválida.")
        BigDecimal volumeLarguraMm,

        @NotNull(message = "Informe a profundidade do volume de impressão.")
        @DecimalMin(value = "0.00", inclusive = false, message = "A profundidade deve ser maior que zero.")
        @Digits(integer = 5, fraction = 2, message = "Profundidade inválida.")
        BigDecimal volumeProfundidadeMm,

        @NotNull(message = "Informe a altura do volume de impressão.")
        @DecimalMin(value = "0.00", inclusive = false, message = "A altura deve ser maior que zero.")
        @Digits(integer = 5, fraction = 2, message = "Altura inválida.")
        BigDecimal volumeAlturaMm,

        @NotNull(message = "Informe o valor da hora-máquina.")
        @DecimalMin(value = "0.00", message = "O valor da hora-máquina não pode ser negativo.")
        @Digits(integer = 10, fraction = 2, message = "O valor da hora-máquina deve ter no máximo 2 casas decimais.")
        BigDecimal valorHoraMaquina,

        @NotNull(message = "Informe o valor da hora de mão de obra.")
        @DecimalMin(value = "0.00", message = "O valor da hora de mão de obra não pode ser negativo.")
        @Digits(integer = 10, fraction = 2, message = "O valor da hora de mão de obra deve ter no máximo 2 casas decimais.")
        BigDecimal valorHoraMaoDeObra,

        @NotNull(message = "Informe o % de falhas.")
        @DecimalMin(value = "0.00", message = "O % de falhas não pode ser negativo.")
        @DecimalMax(value = "99.99", message = "O % de falhas deve ser menor que 100.")
        @Digits(integer = 2, fraction = 2, message = "Percentual inválido.")
        BigDecimal percentualFalhas,

        @NotNull(message = "Informe o % de imposto.")
        @DecimalMin(value = "0.00", message = "O % de imposto não pode ser negativo.")
        @DecimalMax(value = "99.99", message = "O % de imposto deve ser menor que 100.")
        @Digits(integer = 2, fraction = 2, message = "Percentual inválido.")
        BigDecimal percentualImposto,

        @NotNull(message = "Informe o % de taxa.")
        @DecimalMin(value = "0.00", message = "O % de taxa não pode ser negativo.")
        @DecimalMax(value = "99.99", message = "O % de taxa deve ser menor que 100.")
        @Digits(integer = 2, fraction = 2, message = "Percentual inválido.")
        BigDecimal percentualTaxa,

        @NotNull(message = "Informe a margem alvo.")
        @DecimalMin(value = "0.00", message = "A margem alvo não pode ser negativa.")
        @DecimalMax(value = "99.99", message = "A margem alvo deve ser menor que 100.")
        @Digits(integer = 2, fraction = 2, message = "Percentual inválido.")
        BigDecimal margemAlvo,

        @NotNull(message = "Informe o % de sinal padrão das encomendas.")
        @DecimalMin(value = "0.00", inclusive = false, message = "O % de sinal deve ser maior que zero.")
        @DecimalMax(value = "100.00", message = "O % de sinal deve ser no máximo 100.")
        @Digits(integer = 3, fraction = 2, message = "Percentual inválido.")
        BigDecimal percentualSinalPadrao,

        @NotNull(message = "Informe o valor do frete.")
        @DecimalMin(value = "0.00", message = "O frete não pode ser negativo.")
        @Digits(integer = 10, fraction = 2, message = "O frete deve ter no máximo 2 casas decimais.")
        BigDecimal freteValor,

        @NotNull(message = "Informe o prazo do frete em dias úteis.")
        @Min(value = 0, message = "O prazo do frete não pode ser negativo.")
        @Max(value = 90, message = "O prazo do frete deve ser de no máximo 90 dias úteis.")
        Integer fretePrazoDias,

        @NotNull(message = "Informe os dias de preparo da pronta entrega.")
        @Min(value = 0, message = "O preparo não pode ser negativo.")
        @Max(value = 30, message = "O preparo deve ser de no máximo 30 dias úteis.")
        Integer preparoProntaEntregaDias,

        @NotNull(message = "Informe o prazo para pagamento em minutos.")
        @Min(value = 5, message = "O prazo para pagamento deve ser de pelo menos 5 minutos.")
        @Max(value = 10080, message = "O prazo para pagamento deve ser de no máximo 7 dias (10080 minutos).")
        Integer expiracaoReservaMinutos
) {
}
