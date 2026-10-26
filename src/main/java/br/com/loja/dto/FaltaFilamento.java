package br.com.loja.dto;

import java.math.BigDecimal;

/** Filamento que não tem gramas suficientes para uma produção. */
public record FaltaFilamento(Long filamentoId, String filamento, BigDecimal necessarioGramas,
                             BigDecimal disponivelGramas) {
}
