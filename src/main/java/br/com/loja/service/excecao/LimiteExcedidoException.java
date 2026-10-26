package br.com.loja.service.excecao;

/** Muitas requisições do mesmo IP ou e-mail. Vira resposta 429. */
public class LimiteExcedidoException extends RuntimeException {

    public LimiteExcedidoException(String mensagem) {
        super(mensagem);
    }
}
