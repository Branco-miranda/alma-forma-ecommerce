package br.com.loja.model;

/**
 * Onde o produto é vendido. O site usa o preço de venda do produto; nos marketplaces o preço é
 * digitado por produto (ou vale o sugerido). Por enquanto só há exportação (CSV para o Bling), sem
 * integração direta com as APIs dos marketplaces.
 */
public enum Canal {
    SITE("Site"),
    MERCADO_LIVRE("Mercado Livre"),
    SHOPEE("Shopee");

    private final String nome;

    Canal(String nome) {
        this.nome = nome;
    }

    public String getNome() {
        return nome;
    }

    /** true para os canais cujo preço é digitado à parte (todos menos o site). */
    public boolean isMarketplace() {
        return this != SITE;
    }
}
