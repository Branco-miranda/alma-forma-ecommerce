package br.com.loja.model;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Região da tabela de reserva pelas faixas de CEP, uma capital (ou divisa de faixa) por linha. */
class RegiaoFreteTest {

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource({
            "01001000, SUDESTE",       // São Paulo
            "20040002, SUDESTE",       // Rio de Janeiro
            "29000000, SUDESTE",       // Vitória (ES)
            "39999999, SUDESTE",       // fim de MG
            "40010000, NORDESTE",      // Salvador
            "65999999, NORDESTE",      // fim do MA
            "66000000, NORTE",         // Belém
            "69900000, NORTE",         // Rio Branco
            "70040000, CENTRO_OESTE",  // Brasília
            "74000000, CENTRO_OESTE",  // Goiânia
            "76800000, NORTE",         // Porto Velho (RO)
            "77000000, NORTE",         // Palmas (TO)
            "78000000, CENTRO_OESTE",  // Cuiabá
            "79000000, CENTRO_OESTE",  // Campo Grande
            "80010000, SUL",           // Curitiba
            "88000000, SUL",           // Florianópolis
            "90010000, SUL",           // Porto Alegre
    })
    void regiaoPeloCep(String cep, RegiaoFrete esperada) {
        assertThat(RegiaoFrete.doCep(cep)).isEqualTo(esperada);
    }
}
