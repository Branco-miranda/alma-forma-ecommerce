package br.com.loja.service.excecao;

/** Arquivo acima do tamanho máximo. Vira resposta 413. */
public class ImagemMuitoGrandeException extends RuntimeException {

    public ImagemMuitoGrandeException(String mensagem) {
        super(mensagem);
    }
}
