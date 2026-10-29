package br.com.loja.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** CNPJ numérico e alfanumérico (formato da Receita a partir de julho de 2026). */
class CnpjTest {

    @Test
    void aceitaCnpjNumericoValidoComOuSemPontuacao() {
        assertThat(Cnpj.valido(Cnpj.normalizar("11.222.333/0001-81"))).isTrue();
        assertThat(Cnpj.valido(Cnpj.normalizar("11222333000181"))).isTrue();
    }

    @Test
    void aceitaOExemploAlfanumericoDaReceita() {
        assertThat(Cnpj.normalizar("12.abc.345/01de-35")).isEqualTo("12ABC34501DE35");
        assertThat(Cnpj.valido("12ABC34501DE35")).isTrue();
    }

    @Test
    void recusaDigitoErradoTamanhoErradoERepetidos() {
        assertThat(Cnpj.valido("11222333000182")).isFalse();
        assertThat(Cnpj.valido("12ABC34501DE36")).isFalse();
        assertThat(Cnpj.valido("1122233300018")).isFalse();
        assertThat(Cnpj.valido("11111111111111")).isFalse();
        // Os dois dígitos verificadores são sempre números.
        assertThat(Cnpj.valido("12ABC34501DEA5")).isFalse();
    }

    @Test
    void formata() {
        assertThat(Cnpj.formatar("11222333000181")).isEqualTo("11.222.333/0001-81");
        assertThat(Cnpj.formatar("12ABC34501DE35")).isEqualTo("12.ABC.345/01DE-35");
    }
}
