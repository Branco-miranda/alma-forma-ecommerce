package br.com.loja.dto;

import br.com.loja.model.EtapaFunil;

import java.time.LocalDate;
import java.util.List;

/**
 * Funil de compra do período.
 *
 * @param etapas na ordem do funil; {@code percentual} = quantidade ÷ produtos vistos × 100 (nulo se ninguém viu produto)
 */
public record FunilResposta(int dias, LocalDate desde, List<Etapa> etapas) {

    public record Etapa(EtapaFunil etapa, long quantidade, Double percentual) {
    }
}
