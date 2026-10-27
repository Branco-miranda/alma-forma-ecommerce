package br.com.loja.dto;

import br.com.loja.model.MetodoPagamento;
import jakarta.validation.constraints.NotNull;

/** Corpo de POST /api/pedidos/{token}/pagamento e /api/encomendas/{token}/pagamento. */
public record PagamentoRequisicao(
        @NotNull(message = "Escolha Pix ou cartão.")
        MetodoPagamento metodo
) {
}
