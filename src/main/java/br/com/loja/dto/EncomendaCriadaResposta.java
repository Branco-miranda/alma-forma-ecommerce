package br.com.loja.dto;

import br.com.loja.model.StatusEncomenda;

/**
 * Resposta da criação de encomenda.
 *
 * @param token código do link de acompanhamento (GET /api/encomendas/{token}); guarde-o
 */
public record EncomendaCriadaResposta(String token, StatusEncomenda status, String mensagem) {
}
