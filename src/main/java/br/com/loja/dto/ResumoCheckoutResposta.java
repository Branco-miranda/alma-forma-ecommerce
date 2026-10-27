package br.com.loja.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.List;

/**
 * Resumo do checkout calculado no servidor. O frete (que depende do CEP) vem de POST /api/frete/cotar.
 *
 * @param prazoProducaoDias dias úteis até a peça estar pronta para postar (o maior entre os itens)
 * @param freteGratisAcima  valor de produtos a partir do qual o frete mais barato sai grátis (omitido se desligado)
 * @param pagamentoOnline   false se o gateway não está configurado (aí o pagamento é combinado depois)
 * @param parcelasMaximas   máximo de parcelas no cartão (1 = só à vista)
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ResumoCheckoutResposta(List<CarrinhoResposta.ItemConferido> itens, BigDecimal subtotal,
                                     int prazoProducaoDias, BigDecimal freteGratisAcima, boolean podeFinalizar,
                                     boolean pagamentoOnline, int parcelasMaximas) {
}
