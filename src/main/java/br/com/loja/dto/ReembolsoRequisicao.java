package br.com.loja.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Registro do reembolso feito no painel do gateway (POST /api/admin/cobrancas/{id}/reembolso). */
public record ReembolsoRequisicao(
        @NotNull(message = "Informe o valor reembolsado.")
        @DecimalMin(value = "0.01", message = "O valor deve ser maior que zero.")
        @Digits(integer = 10, fraction = 2, message = "O valor deve ter no máximo 2 casas decimais.")
        BigDecimal valor,

        @NotBlank(message = "Conte o motivo (ex.: pago depois do cancelamento).")
        @Size(max = 500, message = "A observação deve ter no máximo 500 caracteres.")
        String observacao
) {
}
