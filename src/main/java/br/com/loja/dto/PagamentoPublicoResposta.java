package br.com.loja.dto;

import br.com.loja.model.MetodoPagamento;
import br.com.loja.model.StatusCobranca;

/**
 * Última tentativa de pagamento, como o cliente vê (sem IDs do gateway). Só aparece enquanto o pedido
 * (ou o sinal) aguarda pagamento.
 *
 * @param status PENDENTE, EM_ANALISE, RECUSADA, EXPIRADA ou CANCELADA (um valor divergente aparece como EM_ANALISE)
 */
public record PagamentoPublicoResposta(MetodoPagamento metodo, StatusCobranca status) {
}
