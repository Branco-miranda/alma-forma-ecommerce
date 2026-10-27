package br.com.loja.model;

/** Como o cliente escolheu pagar no checkout. Boleto não é aceito. */
public enum MetodoPagamento {

    PIX("Pix"),
    CARTAO("cartão");

    private final String nome;

    MetodoPagamento(String nome) {
        this.nome = nome;
    }

    public String getNome() {
        return nome;
    }
}
