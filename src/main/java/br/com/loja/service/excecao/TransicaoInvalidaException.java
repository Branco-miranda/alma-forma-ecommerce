package br.com.loja.service.excecao;

/** Mudança de status que o fluxo da encomenda não permite. Vira resposta 409. */
public class TransicaoInvalidaException extends RuntimeException {

    public TransicaoInvalidaException(String mensagem) {
        super(mensagem);
    }
}
