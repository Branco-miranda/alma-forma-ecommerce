package br.com.loja.frete;

/** A transportadora não respondeu (fora do ar, demorou, recusou o token...). O checkout usa a tabela de reserva. */
public class FreteIndisponivelException extends RuntimeException {

    public FreteIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
