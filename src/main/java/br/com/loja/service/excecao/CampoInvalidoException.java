package br.com.loja.service.excecao;

/**
 * Regra de validação que depende de mais de um campo (ex.: prazo obrigatório só quando o produto
 * é sob encomenda). Vira resposta 400 no mesmo formato da validação comum, com o nome do campo.
 */
public class CampoInvalidoException extends RuntimeException {

    private final String campo;

    public CampoInvalidoException(String campo, String mensagem) {
        super(mensagem);
        this.campo = campo;
    }

    public String getCampo() {
        return campo;
    }
}
