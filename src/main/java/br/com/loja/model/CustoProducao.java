package br.com.loja.model;

import java.math.BigDecimal;

/**
 * Custo de uma unidade de uma variante, item a item (ver CalculadoraDeCusto). Calculado na hora,
 * nunca gravado no banco.
 *
 * @param completo      false se alguma peça ainda não tem filamento definido nesta variante
 *                      (o material dessa peça fica de fora e o custo sai menor que o real)
 * @param precoSugerido custo / (1 - margem alvo - imposto - taxa)
 */
public record CustoProducao(
        BigDecimal energia,
        BigDecimal material,
        BigDecimal horaMaquina,
        BigDecimal maoDeObra,
        BigDecimal embalagem,
        BigDecimal componentes,
        BigDecimal falhas,
        BigDecimal total,
        BigDecimal precoSugerido,
        boolean completo
) {
}
