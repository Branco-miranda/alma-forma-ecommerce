package br.com.loja.chat;

import br.com.loja.model.MotivoFalhaChat;

/** O agente não aceitou ou não respondeu. O motivo é FILA_CHEIA ou AGENTE_FORA_DO_AR. */
public class AgenteIndisponivelException extends RuntimeException {

    private final MotivoFalhaChat motivo;

    public AgenteIndisponivelException(MotivoFalhaChat motivo, String mensagem, Throwable causa) {
        super(mensagem, causa);
        this.motivo = motivo;
    }

    public MotivoFalhaChat getMotivo() {
        return motivo;
    }
}
