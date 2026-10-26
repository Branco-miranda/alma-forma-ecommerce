package br.com.loja.service.excecao;

/** Vira resposta 409, ex.: slug já usado por outro produto. */
public class ConflitoException extends RuntimeException {

    public ConflitoException(String mensagem) {
        super(mensagem);
    }
}
