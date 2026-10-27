package br.com.loja.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class DiasUteisTest {

    @Test
    void pulaFinsDeSemana() {
        LocalDate sexta = LocalDate.of(2026, 10, 30);
        assertThat(DiasUteis.somar(sexta, 1)).isEqualTo(LocalDate.of(2026, 11, 2));   // segunda
        assertThat(DiasUteis.somar(sexta, 5)).isEqualTo(LocalDate.of(2026, 11, 6));   // sexta seguinte
    }

    @Test
    void comecandoNoSabado() {
        LocalDate sabado = LocalDate.of(2026, 10, 31);
        assertThat(DiasUteis.somar(sabado, 1)).isEqualTo(LocalDate.of(2026, 11, 2));
    }

    @Test
    void zeroDiasEhOProprioDia() {
        LocalDate quarta = LocalDate.of(2026, 10, 28);
        assertThat(DiasUteis.somar(quarta, 0)).isEqualTo(quarta);
        assertThat(DiasUteis.somar(quarta, 8)).isEqualTo(LocalDate.of(2026, 11, 9)); // 2 fins de semana no meio
    }
}
