package br.com.loja.chat;

import br.com.loja.config.ChatProperties;
import br.com.loja.model.MotivoFalhaChat;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Cliente do agente sem servidor nenhum: porta fechada (agente desligado) e configuração ausente. */
class AgenteAtendimentoHttpTest {

    @Test
    void portaFechadaViraAgenteForaDoAr() throws IOException {
        int porta;
        try (ServerSocket livre = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            porta = livre.getLocalPort(); // fechada logo em seguida: ninguém escuta nela
        }
        AgenteAtendimentoHttp agente = new AgenteAtendimentoHttp(propriedades("http://127.0.0.1:" + porta, "chave"));

        assertThatThrownBy(() -> agente.enviar("Oi", "site-1", List.of()))
                .isInstanceOf(AgenteIndisponivelException.class)
                .extracting(e -> ((AgenteIndisponivelException) e).getMotivo())
                .isEqualTo(MotivoFalhaChat.AGENTE_FORA_DO_AR);
        assertThatThrownBy(() -> agente.consultar("ag-1")).isInstanceOf(AgenteIndisponivelException.class);
    }

    @Test
    void semUrlOuSemChaveNemTentaConectar() {
        assertThat(new AgenteAtendimentoHttp(propriedades("", "chave")).configurado()).isFalse();
        AgenteAtendimentoHttp semChave = new AgenteAtendimentoHttp(propriedades("http://127.0.0.1:1", " "));

        assertThat(semChave.configurado()).isFalse();
        assertThatThrownBy(() -> semChave.enviar("Oi", "site-1", List.of()))
                .isInstanceOf(AgenteIndisponivelException.class)
                .hasMessage("Agente não configurado.");
    }

    private static ChatProperties propriedades(String url, String chave) {
        return new ChatProperties(20, 30, 2, Duration.ofDays(90),
                new ChatProperties.Agente(url, chave, Duration.ofSeconds(1), Duration.ofSeconds(1), 5, Duration.ofMinutes(30)));
    }
}
