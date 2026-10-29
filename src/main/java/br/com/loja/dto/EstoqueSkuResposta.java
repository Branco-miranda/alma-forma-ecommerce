package br.com.loja.dto;

import br.com.loja.model.Disponibilidade;
import br.com.loja.model.StatusProduto;

/**
 * Estoque de uma variante, para conferir com o Bling e os marketplaces (só no painel).
 *
 * @param estoque       peças prontas livres para vender (já sem as reservadas)
 * @param reservado     peças prontas reservadas em pedidos do site que ainda não saíram
 * @param fisico        estoque + reservado: o que deve estar na prateleira
 * @param estoqueCanais o que vai para os canais (CSV do Bling): o estoque, ou o número fixo das
 *                      Configurações para itens sob encomenda
 * @param diasPreparo   dias de preparo informados aos canais (Cross-Docking no Bling): prazo de produção
 *                      sob encomenda, ou o preparo da pronta entrega
 */
public record EstoqueSkuResposta(
        String sku,
        Long produtoId,
        String produto,
        String variante,
        StatusProduto status,
        Disponibilidade disponibilidade,
        int estoque,
        int reservado,
        int fisico,
        int estoqueCanais,
        int diasPreparo
) {
}
