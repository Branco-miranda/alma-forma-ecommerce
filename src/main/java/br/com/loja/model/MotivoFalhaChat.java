package br.com.loja.model;

/**
 * Por que uma pergunta do chat ficou sem resposta.
 * <ul>
 *   <li>FILA_CHEIA: o agente recusou porque a fila dele está cheia (429);</li>
 *   <li>AGENTE_FORA_DO_AR: sem conexão, demorou demais, recusou a chave ou respondeu algo inesperado;</li>
 *   <li>ERRO_NO_AGENTE: o agente aceitou, mas o processamento falhou (status "erro");</li>
 *   <li>SEM_RESULTADO: o agente não conhece mais a pergunta (reiniciou ou o resultado expirou).</li>
 * </ul>
 */
public enum MotivoFalhaChat {

    FILA_CHEIA,
    AGENTE_FORA_DO_AR,
    ERRO_NO_AGENTE,
    SEM_RESULTADO
}
