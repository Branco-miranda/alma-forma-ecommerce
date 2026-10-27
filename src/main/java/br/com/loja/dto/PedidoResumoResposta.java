package br.com.loja.dto;

import br.com.loja.model.StatusPedido;

import java.math.BigDecimal;
import java.time.Instant;

/** Linha da lista de pedidos do painel. */
public record PedidoResumoResposta(Long id, StatusPedido status, String clienteNome, int quantidadeItens,
                                   BigDecimal total, Instant pagarAte, Instant criadoEm) {
}
