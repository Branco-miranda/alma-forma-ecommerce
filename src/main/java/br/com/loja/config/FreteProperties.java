package br.com.loja.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Frete (loja.frete.* no application.properties). Token, CEP de origem e ambiente vêm de variáveis
 * de ambiente; frete grátis e tabela de reserva ficam nas Configurações do painel.
 *
 * @param cacheDuracao quanto tempo uma cotação (CEP + pacote) é reaproveitada sem consultar de novo
 * @param cacheMaximo  quantas cotações cabem no cache (memória limitada)
 */
@ConfigurationProperties(prefix = "loja.frete")
public record FreteProperties(Duration cacheDuracao, int cacheMaximo, MelhorEnvio melhorEnvio) {

    /**
     * @param token        token de acesso gerado no painel do Melhor Envio (escopo shipping-calculate)
     * @param sandbox      true = ambiente de testes do Melhor Envio (padrão)
     * @param cepOrigem    CEP de onde as encomendas saem (8 números)
     * @param contato      e-mail técnico exigido pelo Melhor Envio no User-Agent
     * @param servicos     IDs dos serviços aceitos, separados por vírgula (vazio = todos)
     * @param tempoConexao limite para abrir a conexão
     * @param tempoResposta limite para a resposta chegar
     */
    public record MelhorEnvio(String token, boolean sandbox, String cepOrigem, String contato, String servicos,
                              String urlSandbox, String urlProducao, Duration tempoConexao, Duration tempoResposta) {

        public String url() {
            return sandbox ? urlSandbox : urlProducao;
        }

        /** Sem token ou sem CEP de origem válido, o checkout usa direto a tabela de reserva. */
        public boolean configurado() {
            return token != null && !token.isBlank() && cepOrigem != null && cepOrigem.replaceAll("\\D", "").length() == 8;
        }
    }
}
