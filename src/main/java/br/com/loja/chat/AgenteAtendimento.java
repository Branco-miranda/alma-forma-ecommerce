package br.com.loja.chat;

import java.util.List;
import java.util.Optional;

/**
 * Agente de IA do atendimento (outro projeto: FastAPI num servidor local, alcançado por um túnel). A
 * implementação real é {@link AgenteAtendimentoHttp}; os testes usam um agente simulado na mesma interface HTTP.
 */
public interface AgenteAtendimento {

    /** Sem URL ou sem chave, o chat responde que o atendimento está indisponível. */
    boolean configurado();

    /**
     * Manda a pergunta ao agente (POST /perguntas).
     *
     * @return o ID da pergunta no agente, para consultar o resultado
     * @throws AgenteIndisponivelException fila cheia, fora do ar, chave recusada ou resposta inesperada
     */
    String enviar(String texto, String usuarioId, List<TrocaAnterior> historico);

    /**
     * Consulta o resultado (GET /perguntas/{id}).
     *
     * @return vazio se o agente não conhece mais a pergunta (reiniciou ou o resultado expirou)
     * @throws AgenteIndisponivelException fora do ar, chave recusada ou resposta inesperada
     */
    Optional<Resultado> consultar(String id);

    /** Uma troca anterior da conversa, como o agente espera no campo "historico". */
    record TrocaAnterior(String pergunta, String resposta) {
    }

    /**
     * @param status  na_fila, processando, concluido ou erro
     * @param origem  faq, claude ou indisponivel (só quando concluído)
     * @param tempoMs quanto o agente levou (só quando concluído)
     */
    record Resultado(String status, String resposta, String origem, Integer tempoMs) {
    }
}
