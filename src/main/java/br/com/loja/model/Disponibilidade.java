package br.com.loja.model;

public enum Disponibilidade {
    /** Há (ou haverá) peças prontas; o estoque é controlado por variante. */
    EM_ESTOQUE,
    /** Feito depois do pedido; exige prazo de produção em dias. */
    SOB_ENCOMENDA
}
