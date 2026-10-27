package br.com.loja.dto;

import br.com.loja.model.MetodoPagamento;

import java.math.BigDecimal;
import java.time.Instant;

/** @param url página de pagamento do gateway, para onde o navegador deve ir */
public record PagamentoIniciadoResposta(String url, MetodoPagamento metodo, BigDecimal valor, Instant pagarAte) {
}
