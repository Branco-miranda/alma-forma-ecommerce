package br.com.loja.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Limites das encomendas personalizadas (loja.encomendas.* no application.properties).
 *
 * @param limitePorIpHora    quantas encomendas um mesmo IP pode criar por hora
 * @param limitePorEmailDia  quantas encomendas um mesmo e-mail pode criar em 24 horas
 * @param maxImagens         imagens de referência por encomenda
 */
@ConfigurationProperties(prefix = "loja.encomendas")
public record EncomendasProperties(int limitePorIpHora, int limitePorEmailDia, int maxImagens) {
}
