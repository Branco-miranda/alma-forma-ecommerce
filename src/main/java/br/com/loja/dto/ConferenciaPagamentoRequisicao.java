package br.com.loja.dto;

import jakarta.validation.constraints.Pattern;

/**
 * Corpo (opcional) de POST /api/pedidos/{token}/pagamento/conferir: o ID que o gateway põe na URL de
 * volta (payment_id). Só serve para saber QUAL pagamento consultar: o status vem sempre da API do gateway.
 */
public record ConferenciaPagamentoRequisicao(
        @Pattern(regexp = "^[0-9]{1,20}$", message = "ID de pagamento inválido.")
        String pagamentoId
) {
}
