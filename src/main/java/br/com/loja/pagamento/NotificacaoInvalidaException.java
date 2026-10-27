package br.com.loja.pagamento;

/** Notificação sem assinatura válida: não veio do gateway (ou foi alterada). Vira resposta 401. */
public class NotificacaoInvalidaException extends RuntimeException {

    public NotificacaoInvalidaException(String mensagem) {
        super(mensagem);
    }
}
