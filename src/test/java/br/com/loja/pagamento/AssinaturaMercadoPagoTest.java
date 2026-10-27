package br.com.loja.pagamento;

import br.com.loja.model.StatusCobranca;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Assinatura do webhook do Mercado Pago. Os valores esperados foram calculados fora da aplicação
 * (openssl dgst -sha256 -hmac), para o teste não depender do próprio código que testa.
 */
class AssinaturaMercadoPagoTest {

    private static final String SEGREDO = "segredo-de-teste";
    private static final String REQUISICAO = "bb56a2f1-6aae-46ac-982e-9dcd3581d08e";
    private static final String V1 = "860ac38339722866664f7a6b3cd9ceff16bfca9c96d5b3ceec99c42264da3875";

    @Test
    void assinaturaCorretaConfere() {
        assertThat(AssinaturaMercadoPago.valida("ts=1704908010,v1=" + V1, REQUISICAO, "123456", SEGREDO)).isTrue();
        // Espaços e a ordem das partes não importam.
        assertThat(AssinaturaMercadoPago.valida(" v1=" + V1 + " , ts=1704908010", REQUISICAO, "123456", SEGREDO)).isTrue();
    }

    @Test
    void qualquerParteDiferenteInvalida() {
        assertThat(AssinaturaMercadoPago.valida("ts=1704908010,v1=" + V1, REQUISICAO, "123457", SEGREDO)).isFalse();
        assertThat(AssinaturaMercadoPago.valida("ts=1704908011,v1=" + V1, REQUISICAO, "123456", SEGREDO)).isFalse();
        assertThat(AssinaturaMercadoPago.valida("ts=1704908010,v1=" + V1, "outra-requisicao", "123456", SEGREDO)).isFalse();
        assertThat(AssinaturaMercadoPago.valida("ts=1704908010,v1=" + V1, REQUISICAO, "123456", "outro-segredo")).isFalse();
    }

    @Test
    void cabecalhoAusenteOuMalFormadoInvalida() {
        assertThat(AssinaturaMercadoPago.valida(null, REQUISICAO, "123456", SEGREDO)).isFalse();
        assertThat(AssinaturaMercadoPago.valida("", REQUISICAO, "123456", SEGREDO)).isFalse();
        assertThat(AssinaturaMercadoPago.valida("v1=" + V1, REQUISICAO, "123456", SEGREDO)).isFalse();
        assertThat(AssinaturaMercadoPago.valida("ts=1704908010", REQUISICAO, "123456", SEGREDO)).isFalse();
        assertThat(AssinaturaMercadoPago.valida("lixo", REQUISICAO, "123456", SEGREDO)).isFalse();
        // Sem segredo configurado, nada é aceito.
        assertThat(AssinaturaMercadoPago.valida("ts=1704908010,v1=" + V1, REQUISICAO, "123456", "")).isFalse();
    }

    @Test
    void partesAusentesSaemDoManifestoEIdAlfanumericoVaiEmMinusculas() {
        assertThat(AssinaturaMercadoPago.manifesto("ABC123def", null, "1704908010")).isEqualTo("id:abc123def;ts:1704908010;");
        assertThat(AssinaturaMercadoPago.valida(
                "ts=1704908010,v1=49bb6c45316807a66c282e98b9e82609ac40eb49e54540ac9dcd6bbd9c32b5b7",
                null, "ABC123DEF", SEGREDO)).isTrue();
    }

    @ParameterizedTest(name = "{0}/{1} → {2}")
    @CsvSource({
            "approved, accredited, APROVADA",
            "pending, pending_waiting_transfer, PENDENTE",
            "authorized, '', PENDENTE",
            "in_process, pending_review_manual, EM_ANALISE",
            "rejected, cc_rejected_insufficient_amount, RECUSADA",
            "cancelled, expired, EXPIRADA",
            "cancelled, by_collector, CANCELADA",
            "refunded, refunded, REEMBOLSADA",
            "charged_back, settled, CONTESTADA",
            "in_mediation, '', CONTESTADA",
            "status_novo, '', PENDENTE",
    })
    void statusDoMercadoPagoViramStatusDaCobranca(String status, String detalhe, StatusCobranca esperado) {
        assertThat(MercadoPagoGateway.status(status, detalhe)).isEqualTo(esperado);
    }
}
