package br.com.loja.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** Teste de unidade puro: não sobe Spring nem banco. */
class MargemTest {

    @Test
    void calculaMargemEmValorEPercentualSobreOPreco() {
        Margem margem = Margem.calcular(new BigDecimal("100.00"), new BigDecimal("60.00"));

        assertThat(margem.valor()).isEqualByComparingTo("40.00");
        assertThat(margem.percentual()).isEqualByComparingTo("40.00");
        assertThat(margem.isPrejuizo()).isFalse();
    }

    @Test
    void arredondaPercentualParaDuasCasas() {
        // 24,40 / 59,90 = 0,407345... -> 40,73%
        Margem margem = Margem.calcular(new BigDecimal("59.90"), new BigDecimal("35.50"));

        assertThat(margem.valor()).isEqualByComparingTo("24.40");
        assertThat(margem.percentual()).isEqualByComparingTo("40.73");
    }

    @Test
    void precoMenorQueCustoDaMargemNegativa() {
        Margem margem = Margem.calcular(new BigDecimal("50.00"), new BigDecimal("60.00"));

        assertThat(margem.valor()).isEqualByComparingTo("-10.00");
        assertThat(margem.percentual()).isEqualByComparingTo("-20.00");
        assertThat(margem.isPrejuizo()).isTrue();
    }

    @Test
    void custoZeroDaMargemDeCemPorCento() {
        Margem margem = Margem.calcular(new BigDecimal("19.99"), BigDecimal.ZERO);

        assertThat(margem.valor()).isEqualByComparingTo("19.99");
        assertThat(margem.percentual()).isEqualByComparingTo("100.00");
    }

    @Test
    void valoresDecimaisSaoExatos() {
        // Com double, 0.3 - 0.1 daria 0.19999999999999998.
        Margem margem = Margem.calcular(new BigDecimal("0.30"), new BigDecimal("0.10"));

        assertThat(margem.valor()).isEqualByComparingTo("0.20");
    }
}
