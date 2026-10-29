package br.com.loja.dto;

import br.com.loja.model.OrigemRespostaChat;
import br.com.loja.model.StatusMensagemChat;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

/**
 * Uma pergunta do chat e a situação dela. Não leva o ID do agente nem o tempo que ele levou.
 *
 * @param id       código para consultar a resposta (GET /api/chat/{id})
 * @param conversa token da conversa (só na resposta do envio, para o navegador guardar)
 * @param aFrente  estimativa de perguntas na frente desta na fila do agente (só em NA_FILA)
 * @param aviso    mensagem para o cliente quando não houve resposta (só em FALHOU)
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ChatMensagemResposta(String id, String conversa, String pergunta, StatusMensagemChat status,
                                   String resposta, OrigemRespostaChat origem, Integer aFrente, String aviso,
                                   Instant criadaEm) {
}
