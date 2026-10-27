package br.com.loja.dto;

import br.com.loja.model.Disponibilidade;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.List;

/**
 * Item da listagem pública (GET /api/produtos): só o necessário para o card da vitrine.
 *
 * @param prazoProducaoDias só para SOB_ENCOMENDA
 * @param cores             nomes das variantes de cor (indicação rápida no card; sem estoque)
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProdutoResumoPublicoResposta(String slug, String nome, BigDecimal precoVenda,
                                           Disponibilidade disponibilidade, Integer prazoProducaoDias,
                                           String imagemPrincipal, List<String> cores) {
}
