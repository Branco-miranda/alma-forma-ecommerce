package br.com.loja.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Pagamento online (loja.pagamentos.* no application.properties). Chaves do gateway vêm de variáveis
 * de ambiente; o máximo de parcelas fica nas Configurações do painel.
 *
 * @param urlPublica                  endereço público da loja (ex.: https://almaforma.com.br), usado nas
 *                                    URLs de volta e de notificação enviadas ao gateway
 * @param validadeSinal               por quanto tempo a página de pagamento do sinal de uma encomenda vale
 * @param limiteConferenciasPorIpHora quantas vezes um mesmo IP pode pedir para conferir um pagamento por hora
 * @param maximoCobrancas             tentativas de pagamento por pedido ou encomenda (anti-abuso)
 */
@ConfigurationProperties(prefix = "loja.pagamentos")
public record PagamentosProperties(String urlPublica, Duration validadeSinal, int limiteConferenciasPorIpHora,
                                   int maximoCobrancas, MercadoPago mercadoPago) {

    /** A URL pública sem a barra final. */
    public String base() {
        return urlPublica == null ? "" : urlPublica.replaceAll("/+$", "");
    }

    /** O gateway só aceita URL de notificação (e volta automática) em HTTPS. */
    public boolean urlPublicaSegura() {
        return base().startsWith("https://");
    }

    /**
     * @param accessToken   Access Token da aplicação no Mercado Pago (credenciais de teste ou de produção)
     * @param webhookSecret assinatura secreta dos webhooks (Suas integrações > Webhooks)
     * @param teste         true = credenciais de teste: o cliente vai para a página de testes do Checkout Pro
     * @param urlApi        endereço da API (trocado nos testes automatizados pelo simulador)
     * @param tempoConexao  limite para abrir a conexão
     * @param tempoResposta limite para a resposta chegar (a notificação tem 22 s para ser respondida)
     */
    public record MercadoPago(String accessToken, String webhookSecret, boolean teste, String urlApi,
                              Duration tempoConexao, Duration tempoResposta) {

        public boolean configurado() {
            return accessToken != null && !accessToken.isBlank();
        }

        public boolean webhookConfigurado() {
            return webhookSecret != null && !webhookSecret.isBlank();
        }
    }
}
