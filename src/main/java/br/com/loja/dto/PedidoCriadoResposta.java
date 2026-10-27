package br.com.loja.dto;

import br.com.loja.model.StatusPedido;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** @param token código do link de acompanhamento (GET /api/pedidos/{token}) */
public record PedidoCriadoResposta(String token, StatusPedido status, BigDecimal total, Instant pagarAte,
                                   LocalDate dataEstimadaEntrega, String mensagem) {
}
