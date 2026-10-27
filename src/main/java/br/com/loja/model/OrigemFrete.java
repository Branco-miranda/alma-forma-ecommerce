package br.com.loja.model;

/** De onde saiu o frete de um pedido. */
public enum OrigemFrete {
    /** Cotado no Melhor Envio. */
    MELHOR_ENVIO,
    /** Tabela fixa por região, usada quando o Melhor Envio falhou ou não atendeu o CEP. */
    TABELA_RESERVA,
    /** Ajustado pelo admin no painel. */
    MANUAL
}
