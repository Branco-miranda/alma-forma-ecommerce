package br.com.loja.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Dados do administrador inicial, lidos de loja.admin-inicial.* no application.properties,
 * que por sua vez vêm das variáveis ADMIN_NOME, ADMIN_EMAIL e ADMIN_SENHA.
 */
@ConfigurationProperties(prefix = "loja.admin-inicial")
public record AdminInicialProperties(String nome, String email, String senha) {
}
