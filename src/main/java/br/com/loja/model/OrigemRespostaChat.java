package br.com.loja.model;

/** Quem respondeu, segundo o agente: respostas prontas (FAQ), o Claude ou a mensagem fixa de indisponível. */
public enum OrigemRespostaChat {

    FAQ,
    CLAUDE,
    INDISPONIVEL
}
