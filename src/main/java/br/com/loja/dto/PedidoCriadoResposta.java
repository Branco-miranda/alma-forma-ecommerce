package br.com.loja.dto;

import br.com.loja.model.StatusPedido;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * @param token          código do link de acompanhamento (GET /api/pedidos/{token})
 * @param urlPagamento   página do gateway para pagar agora (omitida se não abriu)
 * @param avisoPagamento por que o pagamento não abriu, quando não abriu
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PedidoCriadoResposta(String token, StatusPedido status, BigDecimal total, Instant pagarAte,
                                   LocalDate dataEstimadaEntrega, String mensagem, String urlPagamento,
                                   String avisoPagamento) {

    public PedidoCriadoResposta(String token, StatusPedido status, BigDecimal total, Instant pagarAte,
                                LocalDate dataEstimadaEntrega, String mensagem) {
        this(token, status, total, pagarAte, dataEstimadaEntrega, mensagem, null, null);
    }

    public PedidoCriadoResposta comPagamento(String url, String aviso) {
        return new PedidoCriadoResposta(token, status, total, pagarAte, dataEstimadaEntrega, mensagem, url, aviso);
    }
}
