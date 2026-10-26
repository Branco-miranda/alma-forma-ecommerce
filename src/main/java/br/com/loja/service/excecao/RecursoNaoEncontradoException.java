package br.com.loja.service.excecao;

/** Vira resposta 404 (ver TratadorDeErros). */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
