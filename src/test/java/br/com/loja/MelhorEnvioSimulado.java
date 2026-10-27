package br.com.loja;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/**
 * Melhor Envio de mentira: um servidor HTTP de verdade (o do próprio JDK) numa porta livre da
 * máquina. A aplicação usa o cliente real ({@code MelhorEnvioCotacao}), com cabeçalhos, JSON e tempo
 * limite de verdade; só o endereço aponta para cá. Cada teste escolhe a resposta: sucesso, erro ou
 * demora.
 */
public final class MelhorEnvioSimulado {

    /** PAC por R$ 25,00 em 7 dias (igual ao antigo frete fixo), SEDEX por R$ 41,90 e uma que não atende. */
    public static final String RESPOSTA_PADRAO = """
            [
              {"id": 1, "name": "PAC", "price": "25.00", "custom_price": "25.00", "discount": "0.00",
               "currency": "R$", "delivery_time": 7, "custom_delivery_time": 7,
               "company": {"id": 1, "name": "Correios"}},
              {"id": 2, "name": "SEDEX", "price": "39.90", "custom_price": "41.90", "discount": "0.00",
               "currency": "R$", "delivery_time": 2, "custom_delivery_time": 3,
               "company": {"id": 1, "name": "Correios"}},
              {"id": 3, "name": ".Package", "error": "Transportadora não atende este trecho.",
               "company": {"id": 2, "name": "Jadlog"}}
            ]
            """;

    /** O que a aplicação mandou. */
    public record Requisicao(String metodo, String caminho, String autorizacao, String userAgent, String corpo) {
    }

    private final HttpServer servidor;
    private final List<Requisicao> recebidas = new CopyOnWriteArrayList<>();
    private volatile int status;
    private volatile String resposta;
    private volatile Duration atraso;

    private MelhorEnvioSimulado(HttpServer servidor) {
        this.servidor = servidor;
        reiniciar();
    }

    public static MelhorEnvioSimulado iniciar() {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            MelhorEnvioSimulado simulado = new MelhorEnvioSimulado(servidor);
            servidor.createContext("/", simulado::atender);
            // Uma thread por requisição: uma resposta "lenta" não segura as outras.
            servidor.setExecutor(Executors.newCachedThreadPool(r -> {
                Thread t = new Thread(r, "melhor-envio-simulado");
                t.setDaemon(true);
                return t;
            }));
            servidor.start();
            return simulado;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public String url() {
        return "http://" + servidor.getAddress().getHostString() + ":" + servidor.getAddress().getPort();
    }

    /** Volta à resposta padrão, sem demora, e esquece as requisições recebidas. */
    public void reiniciar() {
        status = 200;
        resposta = RESPOSTA_PADRAO;
        atraso = Duration.ZERO;
        recebidas.clear();
    }

    public void responder(int status, String corpo) {
        this.status = status;
        this.resposta = corpo;
    }

    public void demorar(Duration atraso) {
        this.atraso = atraso;
    }

    public List<Requisicao> recebidas() {
        return List.copyOf(recebidas);
    }

    private void atender(HttpExchange troca) throws IOException {
        try (troca) {
            String corpo = new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            recebidas.add(new Requisicao(troca.getRequestMethod(), troca.getRequestURI().getPath(),
                    troca.getRequestHeaders().getFirst("Authorization"), troca.getRequestHeaders().getFirst("User-Agent"),
                    corpo));
            if (!atraso.isZero()) {
                Thread.sleep(atraso);
            }
            byte[] bytes = resposta.getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().add("Content-Type", "application/json");
            troca.sendResponseHeaders(status, bytes.length);
            try (OutputStream saida = troca.getResponseBody()) {
                saida.write(bytes);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            // O cliente desistiu (tempo limite) antes da resposta: esperado no teste de demora.
        }
    }
}
