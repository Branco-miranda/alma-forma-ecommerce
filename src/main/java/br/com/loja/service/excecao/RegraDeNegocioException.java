package br.com.loja.service.excecao;

/** Pedido válido no formato, mas que quebra uma regra da loja. Vira resposta 400. */
public class RegraDeNegocioException extends RuntimeException {

    public RegraDeNegocioException(String mensagem) {
        super(mensagem);
    }
}
