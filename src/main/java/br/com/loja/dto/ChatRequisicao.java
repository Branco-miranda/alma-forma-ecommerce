package br.com.loja.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Pergunta enviada pela janela de chat.
 *
 * @param conversa token da conversa guardado no navegador; vazio (ou desconhecido) abre uma conversa nova
 * @param texto    a pergunta (o agente aceita até 2000 caracteres)
 */
public record ChatRequisicao(
        @Size(max = 64, message = "Conversa inválida.")
        String conversa,

        @NotBlank(message = "Escreva a sua pergunta.")
        @Size(max = 2000, message = "A pergunta pode ter no máximo 2000 caracteres.")
        String texto) {
}
