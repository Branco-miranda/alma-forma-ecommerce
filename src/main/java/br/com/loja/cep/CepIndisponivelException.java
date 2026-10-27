package br.com.loja.cep;

/** O serviço de CEP não respondeu a tempo. Vira resposta 503; a vitrine deixa preencher à mão. */
public class CepIndisponivelException extends RuntimeException {

    public CepIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
