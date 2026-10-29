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
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Agente de atendimento de mentira, com o mesmo contrato HTTP do agente real (api.py do projeto do agente):
 * POST /perguntas → 202 {id} (ou 429 com fila cheia), GET /perguntas/{id} → {status, resposta, origem,
 * tempo_ms} (ou 404), e 401 sem a chave certa no X-API-Key. Os IDs são "ag-1", "ag-2"... na ordem das
 * perguntas, e cada pergunta começa "na_fila" até o teste mudar. A aplicação usa o cliente real
 * ({@code AgenteAtendimentoHttp}); só o endereço aponta para cá.
 */
public final class AgenteSimulado {

    public static final String CHAVE = "chave-de-teste";

    /** O que a aplicação mandou. */
    public record Requisicao(String metodo, String caminho, String chave, String corpo) {
    }

    private record RespostaPronta(String resposta, String origem) {
    }

    private final HttpServer servidor;
    private final List<Requisicao> recebidas = new CopyOnWriteArrayList<>();
    private final Map<String, String> resultados = new ConcurrentHashMap<>();
    private final AtomicInteger contador = new AtomicInteger();
    private volatile Integer statusEnvio;
    private volatile String corpoEnvio;
    private volatile int statusGeral;
    private volatile RespostaPronta naHora;
    private volatile Duration atraso;
    private volatile String chaveAceita;

    private AgenteSimulado(HttpServer servidor) {
        this.servidor = servidor;
        reiniciar();
    }

    public static AgenteSimulado iniciar() {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            AgenteSimulado simulado = new AgenteSimulado(servidor);
            servidor.createContext("/", simulado::atender);
            servidor.setExecutor(Executors.newCachedThreadPool(r -> {
                Thread t = new Thread(r, "agente-simulado");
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

    /** Volta ao normal: aceita tudo, sem demora, IDs recomeçam em ag-1, e esquece o que recebeu. */
    public void reiniciar() {
        recebidas.clear();
        resultados.clear();
        contador.set(0);
        statusEnvio = null;
        corpoEnvio = null;
        statusGeral = 0;
        naHora = null;
        atraso = Duration.ZERO;
        chaveAceita = CHAVE;
    }

    /** As próximas perguntas são recusadas no envio com este status (ex.: 429 fila cheia, 422). */
    public void recusarEnvio(int status, String corpo) {
        this.statusEnvio = status;
        this.corpoEnvio = corpo;
    }

    /** Tudo (envio e consulta) responde este status, como o túnel quando o agente cai (502). 0 = normal. */
    public void foraDoAr(int status) {
        this.statusGeral = status;
    }

    /** As próximas perguntas já saem concluídas no envio, como as respondidas pela FAQ. */
    public void responderNaHora(String resposta, String origem) {
        this.naHora = new RespostaPronta(resposta, origem);
    }

    public void demorar(Duration atraso) {
        this.atraso = atraso;
    }

    /** Aceita só esta chave (para simular a AGENTE_KEY trocada de um lado só). */
    public void aceitarChave(String chave) {
        this.chaveAceita = chave;
    }

    public void processando(String id) {
        resultados.put(id, resultado("processando", null, null, null));
    }

    public void concluir(String id, String resposta, String origem) {
        resultados.put(id, resultado("concluido", resposta, origem, 1200));
    }

    public void falhar(String id) {
        resultados.put(id, resultado("erro", null, null, null));
    }

    /** O agente reiniciou ou o resultado expirou: a consulta passa a dar 404. */
    public void esquecer(String id) {
        resultados.remove(id);
    }

    public List<Requisicao> recebidas() {
        return List.copyOf(recebidas);
    }

    public List<Requisicao> recebidas(String metodo) {
        return recebidas.stream().filter(r -> r.metodo().equals(metodo)).toList();
    }

    private void atender(HttpExchange troca) throws IOException {
        try (troca) {
            String corpo = new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String metodo = troca.getRequestMethod();
            String caminho = troca.getRequestURI().getPath();
            String chave = troca.getRequestHeaders().getFirst("X-API-Key");
            recebidas.add(new Requisicao(metodo, caminho, chave, corpo));
            if (!atraso.isZero()) {
                Thread.sleep(atraso);
            }
            if (statusGeral != 0) {
                enviar(troca, statusGeral, "<html>Bad gateway</html>");
            } else if (!chaveAceita.equals(chave)) {
                enviar(troca, 401, "{\"detail\": \"chave de API inválida\"}");
            } else if (metodo.equals("POST") && caminho.equals("/perguntas")) {
                if (statusEnvio != null) {
                    enviar(troca, statusEnvio, corpoEnvio);
                    return;
                }
                String id = "ag-" + contador.incrementAndGet();
                RespostaPronta pronta = naHora;
                resultados.put(id, pronta == null ? resultado("na_fila", null, null, null)
                        : resultado("concluido", pronta.resposta(), pronta.origem(), 3));
                enviar(troca, 202, "{\"id\": \"" + id + "\"}");
            } else if (metodo.equals("GET") && caminho.startsWith("/perguntas/")) {
                String r = resultados.get(caminho.substring("/perguntas/".length()));
                if (r == null) {
                    enviar(troca, 404, "{\"detail\": \"pergunta não encontrada ou expirada\"}");
                } else {
                    enviar(troca, 200, r);
                }
            } else {
                enviar(troca, 404, "{\"detail\": \"Not Found\"}");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            // O cliente desistiu (tempo limite) antes da resposta: esperado no teste de demora.
        }
    }

    private static void enviar(HttpExchange troca, int status, String corpo) throws IOException {
        byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
        troca.getResponseHeaders().add("Content-Type", corpo.startsWith("<") ? "text/html" : "application/json");
        if (status == 429) {
            troca.getResponseHeaders().add("Retry-After", "5");
        }
        troca.sendResponseHeaders(status, bytes.length);
        try (OutputStream saida = troca.getResponseBody()) {
            saida.write(bytes);
        }
    }

    private static String resultado(String status, String resposta, String origem, Integer tempoMs) {
        return "{\"status\": \"%s\", \"resposta\": %s, \"origem\": %s, \"tempo_ms\": %s}"
                .formatted(status, texto(resposta), texto(origem), tempoMs);
    }

    private static String texto(String valor) {
        return valor == null ? "null" : "\"" + valor.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
