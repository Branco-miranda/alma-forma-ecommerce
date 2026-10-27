package br.com.loja.dto;

import br.com.loja.model.OrigemItemFila;

import java.util.List;

/**
 * Fila de produção com tempo estimado. O tempo de impressão é a soma simples das peças
 * (estimativa conservadora: na prática várias peças pequenas podem dividir a mesma mesa).
 */
public record FilaResposta(List<Item> itens, int tempoImpressaoTotalMin, int tempoMontagemTotalMin,
                           int tempoTotalMin) {

    /**
     * Um item é uma variante do catálogo (varianteId, sku, produto, variante preenchidos; pedidoId se
     * veio de um pedido pago) ou uma encomenda personalizada (encomendaId e descricao preenchidos;
     * tempo vem da estimativa do orçamento, ou 0 se não houver).
     */
    public record Item(Long id, int posicao, Long varianteId, String sku, String produto, String variante,
                       Long encomendaId, Long pedidoId, String descricao, int quantidade, OrigemItemFila origem,
                       int tempoImpressaoMin, int tempoMontagemMin, int tempoTotalMin) {
    }
}
