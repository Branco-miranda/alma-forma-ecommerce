package br.com.loja.dto;

import br.com.loja.model.MotivoFalhaChat;

/**
 * A pergunta foi guardada, mas o agente não a aceitou. Leva o token da conversa (que pode ter acabado de
 * ser criada), para a próxima tentativa continuar nela.
 */
public record ErroChatResposta(String erro, MotivoFalhaChat motivo, String conversa, String id) {
}
