package br.com.loja.dto;

import br.com.loja.model.Disponibilidade;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.List;

/**
 * Produto como o cliente vê na vitrine (GET /api/produtos/{slug}).
 * Propositalmente SEM custo, margem, observações de preparo, origem do modelo e quantidade em
 * estoque: isso nunca pode vazar para o público. Campos nulos são omitidos do JSON.
 *
 * @param prazoProducaoDias só para SOB_ENCOMENDA
 * @param imagens           URLs já na ordem de exibição
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProdutoPublicoResposta(
        String slug,
        String nome,
        String descricao,
        BigDecimal precoVenda,
        Disponibilidade disponibilidade,
        Integer prazoProducaoDias,
        List<VariantePublicaResposta> variantes,
        String imagemPrincipal,
        List<String> imagens
) {

    /**
     * @param disponivel só para EM_ESTOQUE: se há peça pronta (sem revelar quantas). Em produtos
     *                   SOB_ENCOMENDA fica de fora, para não expor o estoque.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record VariantePublicaResposta(String nome, String sku, Boolean disponivel) {
    }
}
