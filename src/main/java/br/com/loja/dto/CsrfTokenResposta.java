package br.com.loja.dto;

/** Nome do cabeçalho e valor do token CSRF que o front-end deve enviar em POST/PUT/DELETE. */
public record CsrfTokenResposta(String cabecalho, String token) {
}
