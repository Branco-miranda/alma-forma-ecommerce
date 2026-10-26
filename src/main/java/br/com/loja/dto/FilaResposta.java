package br.com.loja.dto;

import br.com.loja.model.OrigemItemFila;

import java.util.List;

/**
 * Fila de produção com tempo estimado. O tempo de impressão é a soma simples das peças
 * (estimativa conservadora: na prática várias peças pequenas podem dividir a mesma mesa).
 */
public record FilaResposta(List<Item> itens, int tempoImpressaoTotalMin, int tempoMontagemTotalMin,
                           int tempoTotalMin) {

    public record Item(Long id, int posicao, Long varianteId, String sku, String produto, String variante,
                       int quantidade, OrigemItemFila origem, int tempoImpressaoMin, int tempoMontagemMin,
                       int tempoTotalMin) {
    }
}
