package br.com.loja.dto;

import br.com.loja.model.EtapaFunil;
import br.com.loja.model.StatusPedido;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Corpos das ações do painel sobre pedidos, e do registro do funil. */
public final class PedidoAcoesRequisicao {

    private PedidoAcoesRequisicao() {
    }

    public record MudancaStatus(
            @NotNull(message = "Informe o novo status.") StatusPedido status,
            @Size(max = 500, message = "A observação deve ter no máximo 500 caracteres.") String observacao
    ) {
    }

    public record Rastreio(
            @NotBlank(message = "Informe o código de rastreio.")
            @Size(max = 60, message = "O código deve ter no máximo 60 caracteres.")
            String codigo
    ) {
    }

    /** Ajuste do frete de um pedido ainda não pago (recalcula total e data estimada). */
    public record Frete(
            @NotNull(message = "Informe o valor do frete.")
            @DecimalMin(value = "0.00", message = "O frete não pode ser negativo.")
            @Digits(integer = 10, fraction = 2, message = "O frete deve ter no máximo 2 casas decimais.")
            BigDecimal valor,

            @NotNull(message = "Informe o prazo do frete em dias úteis.")
            @Min(value = 0, message = "O prazo não pode ser negativo.")
            @Max(value = 90, message = "O prazo deve ser de no máximo 90 dias úteis.")
            Integer prazoDias
    ) {
    }

    public record Funil(@NotNull(message = "Informe a etapa.") EtapaFunil etapa) {
    }
}
