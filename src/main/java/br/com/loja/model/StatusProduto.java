package br.com.loja.model;

public enum StatusProduto {
    /** Em edição: só o admin vê. Todo produto nasce assim. */
    RASCUNHO,
    /** Visível na vitrine (rotas públicas). */
    PUBLICADO
}
