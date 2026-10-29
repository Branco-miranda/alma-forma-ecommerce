package br.com.loja.service;

import br.com.loja.config.SegurancaProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Proteção contra força bruta no login: conta, em memória, as senhas erradas por e-mail e por IP numa
 * janela (padrão 15 min). Passou do limite, aquele e-mail (ou IP) fica bloqueado por um tempo, mesmo com a
 * senha certa. O bloqueio é conferido ANTES do BCrypt, então tentativas bloqueadas não gastam CPU.
 *
 * <p>Conta também e-mails que não existem, com a mesma resposta: o bloqueio não revela quais e-mails são
 * de administradores. Em memória como o {@link LimitadorPorIp} (zera ao reiniciar, uma instância só).
 */
@Component
public class TentativasDeLogin {

    private static final int LIMPAR_ACIMA_DE = 10_000;

    private final SegurancaProperties propriedades;
    private final Map<String, Estado> estados = new ConcurrentHashMap<>();

    public TentativasDeLogin(SegurancaProperties propriedades) {
        this.propriedades = propriedades;
    }

    /** Quanto falta para o e-mail ou o IP poderem tentar de novo; vazio se nenhum dos dois está bloqueado. */
    public Optional<Duration> bloqueio(String ip, String email) {
        Instant agora = Instant.now();
        Duration maior = Duration.ZERO;
        for (String chave : new String[]{"ip:" + ip, "email:" + email}) {
            Estado estado = estados.get(chave);
            if (estado != null) {
                synchronized (estado) {
                    if (estado.bloqueadoAte != null && estado.bloqueadoAte.isAfter(agora)) {
                        Duration resta = Duration.between(agora, estado.bloqueadoAte);
                        maior = resta.compareTo(maior) > 0 ? resta : maior;
                    }
                }
            }
        }
        return maior.isZero() ? Optional.empty() : Optional.of(maior);
    }

    public void registrarFalha(String ip, String email) {
        if (estados.size() > LIMPAR_ACIMA_DE) {
            limparAntigos();
        }
        contar("ip:" + ip, propriedades.loginFalhasPorIp());
        contar("email:" + email, propriedades.loginFalhasPorEmail());
    }

    /** Login certo: as falhas daquele e-mail são esquecidas (as do IP continuam contando). */
    public void registrarSucesso(String email) {
        estados.remove("email:" + email);
    }

    /** Zera tudo (usado nos testes). */
    public void limpar() {
        estados.clear();
    }

    private void contar(String chave, int limite) {
        Instant agora = Instant.now();
        Estado estado = estados.computeIfAbsent(chave, c -> new Estado());
        synchronized (estado) {
            descartarAntigas(estado, agora);
            estado.falhas.addLast(agora);
            if (estado.falhas.size() >= limite) {
                estado.bloqueadoAte = agora.plus(propriedades.loginBloqueio());
                estado.falhas.clear();
            }
        }
    }

    private void descartarAntigas(Estado estado, Instant agora) {
        Instant inicio = agora.minus(propriedades.loginJanela());
        while (!estado.falhas.isEmpty() && estado.falhas.peekFirst().isBefore(inicio)) {
            estado.falhas.pollFirst();
        }
    }

    private void limparAntigos() {
        Instant agora = Instant.now();
        estados.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                descartarAntigas(e.getValue(), agora);
                return e.getValue().falhas.isEmpty()
                        && (e.getValue().bloqueadoAte == null || e.getValue().bloqueadoAte.isBefore(agora));
            }
        });
    }

    private static final class Estado {
        private final Deque<Instant> falhas = new ArrayDeque<>();
        private Instant bloqueadoAte;
    }
}
