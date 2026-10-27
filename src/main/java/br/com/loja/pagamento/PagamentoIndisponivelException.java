package br.com.loja.pagamento;

/** O gateway de pagamento não respondeu, recusou a chamada ou não está configurado. Vira resposta 503. */
public class PagamentoIndisponivelException extends RuntimeException {

    public PagamentoIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
