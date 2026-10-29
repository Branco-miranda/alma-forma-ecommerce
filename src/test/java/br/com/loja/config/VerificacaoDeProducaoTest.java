package br.com.loja.config;

import br.com.loja.chat.AgenteAtendimento;
import br.com.loja.pagamento.GatewayPagamento;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/** No perfil "prod", a aplicação não sobe sem HTTPS na URL pública e sem cookie seguro. */
class VerificacaoDeProducaoTest {

    private final GatewayPagamento gateway = mock(GatewayPagamento.class);
    private final AgenteAtendimento agente = mock(AgenteAtendimento.class);

    @Test
    void recusaUrlPublicaSemHttps() {
        assertThatThrownBy(() -> new VerificacaoDeProducao(pagamentos("http://almaforma.com.br"), true, "s3", gateway, agente))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("LOJA_URL_PUBLICA");
    }

    @Test
    void recusaCookieSemSecure() {
        assertThatThrownBy(() -> new VerificacaoDeProducao(pagamentos("https://almaforma.com.br"), false, "s3", gateway, agente))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("cookie.secure");
    }

    @Test
    void sobeComHttpsECookieSeguroMesmoSemGatewayEAgente() {
        assertThatCode(() -> new VerificacaoDeProducao(pagamentos("https://almaforma.com.br"), true, "local", gateway, agente))
                .doesNotThrowAnyException();
    }

    private static PagamentosProperties pagamentos(String url) {
        return new PagamentosProperties(url, Duration.ofHours(24), 30, 10, null);
    }
}
