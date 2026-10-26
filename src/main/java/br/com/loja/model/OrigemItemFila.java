package br.com.loja.model;

/** Motivo de um item estar na fila de produção. */
public enum OrigemItemFila {
    /** Repor estoque de um produto EM_ESTOQUE. */
    ESTOQUE,
    /** Encomenda combinada fora da loja. */
    ENCOMENDA,
    /** Pedido feito na loja. */
    PEDIDO
}
