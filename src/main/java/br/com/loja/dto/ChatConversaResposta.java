package br.com.loja.dto;

import java.util.List;

/** Últimas mensagens de uma conversa, da mais antiga para a mais recente (para a janela de chat reabrir). */
public record ChatConversaResposta(String conversa, List<ChatMensagemResposta> mensagens) {
}
