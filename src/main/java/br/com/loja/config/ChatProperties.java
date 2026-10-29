package br.com.loja.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Chat de atendimento (loja.chat.* no application.properties). URL e chave do agente vêm de variáveis de
 * ambiente; o navegador nunca vê nenhuma das duas.
 *
 * @param limitePorConversaHora perguntas que uma conversa pode enviar por hora
 * @param limitePorIpHora       perguntas que um mesmo IP pode enviar por hora (contado em memória)
 * @param historicoEnviado      quantas trocas anteriores (pergunta + resposta) vão junto para o agente
 * @param retencao              conversas sem pergunta nova há mais que isso são apagadas
 */
@ConfigurationProperties(prefix = "loja.chat")
public record ChatProperties(int limitePorConversaHora, int limitePorIpHora, int historicoEnviado, Duration retencao,
                             Agente agente) {

    /**
     * @param url           endereço do agente (o túnel até ele), sem barra no fim
     * @param chave         valor do cabeçalho X-API-Key (a AGENTE_KEY do agente)
     * @param tempoConexao  limite para abrir a conexão
     * @param tempoResposta limite para a resposta chegar
     * @param tamanhoFila   tamanho da fila do agente (FILA_MAXIMA lá): teto da posição estimada
     * @param expiracao     por quanto tempo o agente guarda o resultado de uma pergunta
     */
    public record Agente(String url, String chave, Duration tempoConexao, Duration tempoResposta, int tamanhoFila,
                         Duration expiracao) {

        public String base() {
            return url == null ? "" : url.trim().replaceAll("/+$", "");
        }

        public boolean configurado() {
            return !base().isBlank() && chave != null && !chave.isBlank();
        }
    }
}
