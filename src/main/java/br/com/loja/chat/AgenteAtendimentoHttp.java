package br.com.loja.chat;

import br.com.loja.config.ChatProperties;
import br.com.loja.model.MotivoFalhaChat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.URI;
import java.net.http.HttpClient;
import java.util.List;
import java.util.Optional;

/**
 * Cliente HTTP do agente de atendimento, conforme o contrato conferido no código dele (api.py):
 * <ul>
 *   <li>POST /perguntas {texto (até 2000), usuario_id (até 100), historico: [{pergunta, resposta}] (até 10)}
 *       com X-API-Key → 202 {id}; fila cheia → 429; chave errada → 401; entrada inválida → 422;</li>
 *   <li>GET /perguntas/{id} com X-API-Key → {status, resposta, origem, tempo_ms}; desconhecida ou expirada → 404.</li>
 * </ul>
 * Tempos limite curtos (conexão ~5 s, resposta ~30 s): passou disso, o cliente vê a mensagem de indisponível.
 *
 * <p>Os logs nunca levam o texto da pergunta nem o corpo das respostas de erro: o 422 do FastAPI repete a
 * entrada recebida, que pode ter e-mail, telefone ou CPF. Só o status HTTP e o tipo da falha.
 */
@Component
public class AgenteAtendimentoHttp implements AgenteAtendimento {

    private static final Logger log = LoggerFactory.getLogger(AgenteAtendimentoHttp.class);
    private static final String CABECALHO_CHAVE = "X-API-Key";

    private final ChatProperties.Agente config;
    private final RestClient cliente;

    public AgenteAtendimentoHttp(ChatProperties propriedades) {
        this.config = propriedades.agente();
        HttpClient http = HttpClient.newBuilder().connectTimeout(config.tempoConexao()).build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(config.tempoResposta());
        this.cliente = RestClient.builder().requestFactory(fabrica).build();
        if (configurado()) {
            log.info("Chat: agente de atendimento em {}.", host(config.base()));
        } else {
            log.warn("Chat: AGENTE_URL ou AGENTE_KEY não configurados; o chat vai responder que o atendimento está indisponível.");
        }
    }

    @Override
    public boolean configurado() {
        return config.configurado();
    }

    @Override
    public String enviar(String texto, String usuarioId, List<TrocaAnterior> historico) {
        exigirConfiguracao();
        PerguntaAceita aceita;
        try {
            aceita = cliente.post().uri(config.base() + "/perguntas")
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .header(CABECALHO_CHAVE, config.chave())
                    .body(new Pergunta(texto, usuarioId, historico))
                    .retrieve()
                    .body(PerguntaAceita.class);
        } catch (HttpClientErrorException.TooManyRequests e) {
            throw new AgenteIndisponivelException(MotivoFalhaChat.FILA_CHEIA, "Fila do agente cheia.", e);
        } catch (RestClientException e) {
            throw foraDoAr("enviar", e);
        }
        if (aceita == null || aceita.id() == null || aceita.id().isBlank()) {
            log.error("Chat: o agente aceitou a pergunta sem devolver o id.");
            throw new AgenteIndisponivelException(MotivoFalhaChat.AGENTE_FORA_DO_AR, "Resposta do agente sem id.", null);
        }
        return aceita.id();
    }

    @Override
    public Optional<Resultado> consultar(String id) {
        exigirConfiguracao();
        try {
            ResultadoPergunta r = cliente.get().uri(config.base() + "/perguntas/{id}", id)
                    .accept(MediaType.APPLICATION_JSON)
                    .header(CABECALHO_CHAVE, config.chave())
                    .retrieve()
                    .body(ResultadoPergunta.class);
            if (r == null || r.status() == null) {
                log.error("Chat: o agente respondeu a consulta sem status.");
                throw new AgenteIndisponivelException(MotivoFalhaChat.AGENTE_FORA_DO_AR, "Resposta do agente sem status.", null);
            }
            return Optional.of(new Resultado(r.status(), r.resposta(), r.origem(), r.tempoMs()));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        } catch (RestClientException e) {
            throw foraDoAr("consultar", e);
        }
    }

    private void exigirConfiguracao() {
        if (!configurado()) {
            throw new AgenteIndisponivelException(MotivoFalhaChat.AGENTE_FORA_DO_AR, "Agente não configurado.", null);
        }
    }

    /** Registra só o status HTTP (ou o tipo da falha de rede), nunca a mensagem, que pode trazer o corpo. */
    private static AgenteIndisponivelException foraDoAr(String acao, RestClientException e) {
        if (e instanceof HttpClientErrorException.Unauthorized) {
            log.error("Chat: o agente recusou a chave (401). Confira se AGENTE_KEY é igual à do agente.");
        } else if (e instanceof RestClientResponseException resposta) {
            log.warn("Chat: falha ao {} no agente (HTTP {}).", acao, resposta.getStatusCode().value());
        } else {
            log.warn("Chat: falha ao {} no agente ({}).", acao, causaRaiz(e).getClass().getSimpleName());
        }
        return new AgenteIndisponivelException(MotivoFalhaChat.AGENTE_FORA_DO_AR, "Agente indisponível.", e);
    }

    private static Throwable causaRaiz(Throwable e) {
        Throwable atual = e;
        while (atual.getCause() != null && atual.getCause() != atual) {
            atual = atual.getCause();
        }
        return atual;
    }

    private static String host(String url) {
        try {
            return URI.create(url).getHost();
        } catch (IllegalArgumentException e) {
            return "(URL inválida)";
        }
    }

    // Corpos no formato do agente (nomes de campo em snake_case, como no Pydantic dele).
    record Pergunta(String texto, @JsonProperty("usuario_id") String usuarioId, List<TrocaAnterior> historico) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PerguntaAceita(String id) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ResultadoPergunta(String status, String resposta, String origem, @JsonProperty("tempo_ms") Integer tempoMs) {
    }
}
