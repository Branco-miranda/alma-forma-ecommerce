package br.com.loja.frete;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Regra da caixa: pesos somados, embalagens deitadas na maior face e empilhadas. */
class PacoteTest {

    @Test
    void umItemDeitaAEmbalagemNaMaiorFace() {
        // Cadastrada "em pé" (altura 25): vira 25 × 12 × 8.
        Pacote pacote = Pacote.empilhar(List.of(volume(400, "8", "12", "25", 1)), new BigDecimal("59.9"));

        assertThat(pacote.pesoGramas()).isEqualTo(400);
        assertThat(pacote.comprimentoCm()).isEqualByComparingTo("25");
        assertThat(pacote.larguraCm()).isEqualByComparingTo("12");
        assertThat(pacote.alturaCm()).isEqualByComparingTo("8");
        assertThat(pacote.valorDeclarado()).isEqualTo(new BigDecimal("59.90"));
        assertThat(pacote.pesoKg()).isEqualByComparingTo("0.4");
    }

    @Test
    void variosItensSomamPesosEEmpilhamAlturas() {
        Pacote pacote = Pacote.empilhar(List.of(
                volume(300, "20", "15", "10", 2),   // 2 × 10 cm de altura
                volume(120, "10", "8", "2.5", 1)),  // + 2,5 cm
                new BigDecimal("114.70"));

        assertThat(pacote.pesoGramas()).isEqualTo(720);
        assertThat(pacote.comprimentoCm()).isEqualByComparingTo("22.5"); // a pilha (22,5) passou a ser a maior medida
        assertThat(pacote.larguraCm()).isEqualByComparingTo("20");
        assertThat(pacote.alturaCm()).isEqualByComparingTo("15");
    }

    @Test
    void mesmasMedidasEmEscalasDiferentesGeramOMesmoPacote() {
        // Importante para o cache: 10 e 10.0 não podem virar chaves diferentes.
        Pacote a = Pacote.empilhar(List.of(volume(300, "20", "15", "10", 1)), new BigDecimal("44.9"));
        Pacote b = Pacote.empilhar(List.of(volume(300, "20.0", "15.00", "10.0", 1)), new BigDecimal("44.90"));
        assertThat(a).isEqualTo(b);
    }

    private static Pacote.Volume volume(int gramas, String c, String l, String a, int quantidade) {
        return new Pacote.Volume(gramas, new BigDecimal(c), new BigDecimal(l), new BigDecimal(a), quantidade);
    }
}
