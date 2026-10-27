package br.com.loja.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Limites do checkout (loja.pedidos.* no application.properties). O prazo para pagar fica nas
 * Configurações do painel, para poder ser mudado sem reiniciar.
 *
 * @param limitePorIpHora   pedidos que um mesmo IP pode criar por hora
 * @param limitePorEmailDia pedidos que um mesmo e-mail pode criar em 24 horas
 */
@ConfigurationProperties(prefix = "loja.pedidos")
public record PedidosProperties(int limitePorIpHora, int limitePorEmailDia) {
}
