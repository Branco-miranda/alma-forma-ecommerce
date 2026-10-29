package br.com.loja.service;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Conta, em memória, quantas criações (encomendas, pedidos, perguntas do chat) cada IP fez na última
 * hora. A chave leva um prefixo ("encomenda:", "pedido:", "chat:"), para cada limite ser contado à parte.
 *
 * <p>Decisão: o IP <b>não é gravado no banco</b> (é dado pessoal, pela LGPD). O custo é que a
 * contagem zera se a aplicação reiniciar e não é compartilhada entre várias instâncias, o que é
 * aceitável para um limite anti-abuso numa loja com um único servidor. O limite por e-mail, que
 * já é gravado na encomenda e no pedido, é conferido no banco.
 */
@Component
public class LimitadorPorIp {

    private static final Duration JANELA = Duration.ofHours(1);
    private static final int LIMPAR_ACIMA_DE = 10_000;

    private final Map<String, Deque<Instant>> registros = new ConcurrentHashMap<>();

    /** True se o IP ainda pode criar (menos de {@code limite} criações na última hora). */
    public boolean permitido(String ip, int limite) {
        Deque<Instant> horarios = registros.get(ip);
        if (horarios == null) {
            return true;
        }
        synchronized (horarios) {
            descartarAntigos(horarios);
            return horarios.size() < limite;
        }
    }

    /** Registra uma criação bem-sucedida. */
    public void registrar(String ip) {
        if (registros.size() > LIMPAR_ACIMA_DE) {
            registros.entrySet().removeIf(e -> {
                synchronized (e.getValue()) {
                    descartarAntigos(e.getValue());
                    return e.getValue().isEmpty();
                }
            });
        }
        Deque<Instant> horarios = registros.computeIfAbsent(ip, chave -> new ArrayDeque<>());
        synchronized (horarios) {
            horarios.addLast(Instant.now());
        }
    }

    /** Zera todas as contagens (usado nos testes). */
    public void limpar() {
        registros.clear();
    }

    private static void descartarAntigos(Deque<Instant> horarios) {
        Instant limite = Instant.now().minus(JANELA);
        while (!horarios.isEmpty() && horarios.peekFirst().isBefore(limite)) {
            horarios.pollFirst();
        }
    }
}
