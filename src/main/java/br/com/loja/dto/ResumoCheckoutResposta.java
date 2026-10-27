package br.com.loja.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Resumo do checkout calculado no servidor.
 *
 * @param prazoProducaoDias   dias úteis até a peça estar pronta para postar (o maior entre os itens)
 * @param prazoTotalDiasUteis produção + frete
 * @param dataEstimadaEntrega hoje + prazo total em dias úteis
 */
public record ResumoCheckoutResposta(List<CarrinhoResposta.ItemConferido> itens, BigDecimal subtotal,
                                     BigDecimal freteValor, int fretePrazoDias, int prazoProducaoDias,
                                     int prazoTotalDiasUteis, LocalDate dataEstimadaEntrega, BigDecimal total,
                                     boolean podeFinalizar) {
}
