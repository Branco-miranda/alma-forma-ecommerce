package br.com.loja;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Mercado Pago de mentira: um servidor HTTP de verdade (o do JDK) numa porta livre. A aplicação usa o
 * cliente real ({@code MercadoPagoGateway}); só o endereço da API aponta para cá.
 * <ul>
 *   <li>POST /checkout/preferences: cria a página "pref-N", N contando de 1 a cada teste (ou responde a falha escolhida);</li>
 *   <li>PUT /checkout/preferences/{id}: encerra a página;</li>
 *   <li>GET /v1/payments/{id}: devolve o pagamento cadastrado pelo teste com {@link #pagamento}, ou 404.</li>
 * </ul>
 */
public final class MercadoPagoSimulado {

    /** O que a aplicação mandou. */
    public record Requisicao(String metodo, String caminho, String autorizacao, String idempotencia, String corpo) {
    }

    private final HttpServer servidor;
    private final List<Requisicao> recebidas = new CopyOnWriteArrayList<>();
    private final Map<String, String> pagamentos = new ConcurrentHashMap<>();
    private final AtomicInteger sequencia = new AtomicInteger();
    private volatile int statusPreferencias;
    private volatile int statusPagamentos;

    private MercadoPagoSimulado(HttpServer servidor) {
        this.servidor = servidor;
        reiniciar();
    }

    public static MercadoPagoSimulado iniciar() {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            MercadoPagoSimulado simulado = new MercadoPagoSimulado(servidor);
            servidor.createContext("/", simulado::atender);
            servidor.setExecutor(Executors.newCachedThreadPool(r -> {
                Thread t = new Thread(r, "mercado-pago-simulado");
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

    public void reiniciar() {
        statusPreferencias = 201;
        statusPagamentos = 200;
        recebidas.clear();
        pagamentos.clear();
        sequencia.set(0);
    }

    /** Cadastra (ou atualiza) um pagamento como a API do Mercado Pago o devolveria. */
    public void pagamento(String id, String referencia, String status, String detalhe, String valor) {
        pagamentos.put(id, """
                {"id": %s, "status": "%s", "status_detail": "%s", "transaction_amount": %s, "currency_id": "BRL",
                 "external_reference": "%s", "payment_method_id": "pix", "payment_type_id": "bank_transfer",
                 "live_mode": false, "payer": {"email": "comprador@exemplo.com"}}
                """.formatted(id, status, detalhe, valor, referencia));
    }

    public void falharPreferencias(int status) {
        this.statusPreferencias = status;
    }

    public void falharPagamentos(int status) {
        this.statusPagamentos = status;
    }

    public List<Requisicao> recebidas() {
        return List.copyOf(recebidas);
    }

    public List<Requisicao> recebidas(String metodo, String prefixo) {
        return recebidas.stream().filter(r -> r.metodo().equals(metodo) && r.caminho().startsWith(prefixo)).toList();
    }

    private void atender(HttpExchange troca) throws IOException {
        try (troca) {
            String corpo = new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String caminho = troca.getRequestURI().getPath();
            String metodo = troca.getRequestMethod();
            recebidas.add(new Requisicao(metodo, caminho, troca.getRequestHeaders().getFirst("Authorization"),
                    troca.getRequestHeaders().getFirst("X-Idempotency-Key"), corpo));

            int status;
            String resposta;
            if (metodo.equals("POST") && caminho.equals("/checkout/preferences")) {
                status = statusPreferencias;
                String id = "pref-" + sequencia.incrementAndGet();
                resposta = status >= 300 ? "{\"message\": \"erro simulado\"}" : """
                        {"id": "%s", "init_point": "https://www.mercadopago.com.br/checkout/v1/redirect?pref_id=%s",
                         "sandbox_init_point": "https://sandbox.mercadopago.com.br/checkout/v1/redirect?pref_id=%s"}
                        """.formatted(id, id, id);
            } else if (metodo.equals("PUT") && caminho.startsWith("/checkout/preferences/")) {
                status = 200;
                resposta = "{}";
            } else if (metodo.equals("GET") && caminho.startsWith("/v1/payments/")) {
                String pagamento = pagamentos.get(caminho.substring("/v1/payments/".length()));
                status = statusPagamentos != 200 ? statusPagamentos : pagamento == null ? 404 : 200;
                resposta = status == 200 ? pagamento : "{\"message\": \"not found\"}";
            } else {
                status = 404;
                resposta = "{}";
            }
            byte[] bytes = resposta.getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().add("Content-Type", "application/json");
            troca.sendResponseHeaders(status, bytes.length);
            try (OutputStream saida = troca.getResponseBody()) {
                saida.write(bytes);
            }
        } catch (IOException e) {
            // O cliente desistiu antes da resposta.
        }
    }
}
