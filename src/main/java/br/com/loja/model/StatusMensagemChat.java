package br.com.loja.model;

/**
 * Situação de uma pergunta do chat, vista pela loja.
 * <ul>
 *   <li>ENVIANDO: gravada, a caminho do agente;</li>
 *   <li>NA_FILA: o agente aceitou e ainda não começou (perguntas da FAQ passam direto para RESPONDIDA);</li>
 *   <li>PROCESSANDO: o agente está consultando o Claude;</li>
 *   <li>RESPONDIDA: tem resposta (inclusive a mensagem fixa de indisponível do agente);</li>
 *   <li>FALHOU: não houve resposta; o motivo fica em {@link MotivoFalhaChat}.</li>
 * </ul>
 */
public enum StatusMensagemChat {

    ENVIANDO,
    NA_FILA,
    PROCESSANDO,
    RESPONDIDA,
    FALHOU;

    /** Ainda pode mudar: vale consultar o agente. */
    public boolean isPendente() {
        return this == ENVIANDO || this == NA_FILA || this == PROCESSANDO;
    }
}
