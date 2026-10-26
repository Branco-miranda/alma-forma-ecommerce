package br.com.loja.service.excecao;

import br.com.loja.dto.FaltaFilamento;

import java.util.List;

/** Produção recusada por falta de filamento. Vira resposta 409 com a lista do que falta. */
public class FilamentoInsuficienteException extends RuntimeException {

    private final List<FaltaFilamento> faltas;

    public FilamentoInsuficienteException(List<FaltaFilamento> faltas) {
        super("Filamento insuficiente para esta produção.");
        this.faltas = List.copyOf(faltas);
    }

    public List<FaltaFilamento> getFaltas() {
        return faltas;
    }
}
