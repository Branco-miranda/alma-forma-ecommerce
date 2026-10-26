package br.com.loja.dto;

import br.com.loja.model.StatusEncomenda;

import java.math.BigDecimal;
import java.time.Instant;

/** Linha da listagem de encomendas do admin. @param valorTotal nulo até orçar */
public record EncomendaResumoResposta(Long id, StatusEncomenda status, String clienteNome, String descricao,
                                      BigDecimal valorTotal, Instant criadoEm) {
}
