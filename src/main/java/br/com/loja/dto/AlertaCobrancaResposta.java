package br.com.loja.dto;

import br.com.loja.model.StatusCobranca;

import java.math.BigDecimal;

/** Cobrança que pede ação do admin, para o Início do painel. Um dos dois IDs (pedido ou encomenda) vem preenchido. */
public record AlertaCobrancaResposta(Long cobrancaId, Long pedidoId, Long encomendaId, StatusCobranca status,
                                     BigDecimal valor, String alerta) {
}
