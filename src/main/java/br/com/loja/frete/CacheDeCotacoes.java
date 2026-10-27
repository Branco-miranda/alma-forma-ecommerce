package br.com.loja.frete;

import br.com.loja.config.FreteProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cache curto das cotações do Melhor Envio, pela chave CEP de destino + pacote (peso, medidas e
 * valor declarado, que mudam o preço). O cliente digita o CEP, escolhe o frete e finaliza em poucos
 * minutos: a segunda consulta (ao criar o pedido) sai daqui, sem depender do serviço externo de novo.
 *
 * <p>Em memória, como o limite por IP: zera ao reiniciar, o que é aceitável. Só respostas de sucesso
 * entram; falhas nunca ficam guardadas.
 */
@Component
public class CacheDeCotacoes {

    private record Chave(String cep, Pacote pacote) {
    }

    private record Entrada(List<CotacaoTransportadora.ServicoCotado> servicos, Instant expiraEm) {
    }

    private final Map<Chave, Entrada> entradas = new ConcurrentHashMap<>();
    private final Duration duracao;
    private final int maximo;

    public CacheDeCotacoes(FreteProperties propriedades) {
        this.duracao = propriedades.cacheDuracao();
        this.maximo = propriedades.cacheMaximo();
    }

    public Optional<List<CotacaoTransportadora.ServicoCotado>> buscar(String cep, Pacote pacote) {
        Entrada entrada = entradas.get(new Chave(cep, pacote));
        if (entrada == null || entrada.expiraEm().isBefore(Instant.now())) {
            return Optional.empty();
        }
        return Optional.of(entrada.servicos());
    }

    public void guardar(String cep, Pacote pacote, List<CotacaoTransportadora.ServicoCotado> servicos) {
        if (entradas.size() >= maximo) {
            Instant agora = Instant.now();
            entradas.values().removeIf(e -> e.expiraEm().isBefore(agora));
            if (entradas.size() >= maximo) {
                entradas.clear(); // cheio de cotações válidas: recomeça (no pior caso, consulta de novo)
            }
        }
        entradas.put(new Chave(cep, pacote), new Entrada(List.copyOf(servicos), Instant.now().plus(duracao)));
    }

    /** Usado pelos testes, para um teste não aproveitar a cotação de outro. */
    public void limpar() {
        entradas.clear();
    }
}
