package br.com.loja.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Margem de um produto, sempre calculada a partir do preço e do custo (nunca gravada no banco).
 *
 * @param valor      preço de venda - custo (negativo = prejuízo)
 * @param percentual margem sobre o preço de venda: (preço - custo) / preço × 100, com 2 casas.
 *                   Ex.: vender por 100 algo que custou 60 dá 40% de margem.
 *                   (Não confundir com markup, que divide pelo custo: 66,67% no mesmo exemplo.)
 */
public record Margem(BigDecimal valor, BigDecimal percentual) {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    public static Margem calcular(BigDecimal precoVenda, BigDecimal custo) {
        BigDecimal valor = precoVenda.subtract(custo).setScale(2, RoundingMode.HALF_UP);
        // O preço é sempre > 0 (validação + CHECK no banco); a guarda evita divisão por zero mesmo assim.
        BigDecimal percentual = precoVenda.signum() == 0
                ? BigDecimal.ZERO.setScale(2)
                : valor.multiply(CEM).divide(precoVenda, 2, RoundingMode.HALF_UP);
        return new Margem(valor, percentual);
    }

    public boolean isPrejuizo() {
        return valor.signum() < 0;
    }
}
