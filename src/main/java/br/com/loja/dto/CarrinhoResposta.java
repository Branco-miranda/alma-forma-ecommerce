package br.com.loja.dto;

import br.com.loja.model.Disponibilidade;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.List;

/**
 * Carrinho conferido pelo servidor: preços atuais do banco e disponibilidade de cada item.
 * Como toda resposta pública, não traz custo nem quantidade em estoque.
 *
 * @param total          soma só dos itens disponíveis
 * @param podeFinalizar  true se há itens e todos estão disponíveis
 */
public record CarrinhoResposta(List<ItemConferido> itens, BigDecimal total, int quantidadeItens, boolean podeFinalizar) {

    /**
     * @param disponivel false se o produto saiu do catálogo, esgotou ou não há a quantidade pedida
     * @param mensagem   motivo, quando não está disponível
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ItemConferido(String sku, String slug, String produto, String variante, String imagem,
                                BigDecimal precoUnitario, int quantidade, BigDecimal subtotal,
                                Disponibilidade disponibilidade, Integer prazoProducaoDias, boolean disponivel,
                                String mensagem) {
    }
}
