package br.com.loja.service.excecao;

/** Arquivo que não é JPEG, PNG nem WEBP. Vira resposta 415. */
public class TipoImagemNaoSuportadoException extends RuntimeException {

    public TipoImagemNaoSuportadoException(String mensagem) {
        super(mensagem);
    }
}
