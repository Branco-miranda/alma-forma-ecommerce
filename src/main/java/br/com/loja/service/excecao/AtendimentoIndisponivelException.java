package br.com.loja.service.excecao;

import br.com.loja.model.MotivoFalhaChat;

/** O agente do chat não aceitou a pergunta (fila cheia ou fora do ar). Vira resposta 503. */
public class AtendimentoIndisponivelException extends RuntimeException {

    private final MotivoFalhaChat motivo;
    private final String conversa;
    private final String mensagemId;

    public AtendimentoIndisponivelException(String mensagem, MotivoFalhaChat motivo, String conversa, String mensagemId) {
        super(mensagem);
        this.motivo = motivo;
        this.conversa = conversa;
        this.mensagemId = mensagemId;
    }

    public MotivoFalhaChat getMotivo() {
        return motivo;
    }

    public String getConversa() {
        return conversa;
    }

    public String getMensagemId() {
        return mensagemId;
    }
}
