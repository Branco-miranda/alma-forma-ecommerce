package br.com.loja.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Resultado de um registro de produção.
 *
 * @param estoque estoque de peças prontas da variante depois da produção
 */
public record ProducaoResposta(Long varianteId, String sku, int quantidadeProduzida, int estoque,
                               List<Consumo> consumo) {

    public record Consumo(Long filamentoId, String filamento, BigDecimal gramasConsumidos,
                          BigDecimal estoqueRestanteGramas) {
    }
}
