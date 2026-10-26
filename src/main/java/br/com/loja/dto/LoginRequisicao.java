package br.com.loja.dto;

/** Corpo JSON de POST /api/auth/login. */
public record LoginRequisicao(String email, String senha) {
}
