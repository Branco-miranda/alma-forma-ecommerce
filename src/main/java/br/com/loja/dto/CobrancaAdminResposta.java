package br.com.loja.dto;

import br.com.loja.model.MetodoPagamento;
import br.com.loja.model.StatusCobranca;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Cobrança como o admin vê no pedido ou na encomenda.
 *
 * @param pagamentoId            ID do pagamento no gateway (para procurar no painel do Mercado Pago)
 * @param checkoutId             ID da página de pagamento (preferência)
 * @param alerta                 o que pede ação do admin (ex.: pago depois do cancelamento); nulo se nada
 * @param podeRegistrarReembolso true se o gateway confirmou dinheiro e o reembolso ainda não foi registrado
 */
public record CobrancaAdminResposta(
        Long id,
        MetodoPagamento metodo,
        BigDecimal valor,
        StatusCobranca status,
        String statusDetalhe,
        String pagamentoId,
        String checkoutId,
        Instant pagarAte,
        Instant aprovadoEm,
        Reembolso reembolso,
        String alerta,
        boolean podeRegistrarReembolso,
        Instant criadoEm,
        Instant atualizadoEm
) {

    public record Reembolso(BigDecimal valor, String observacao, String autor, Instant data) {
    }
}
