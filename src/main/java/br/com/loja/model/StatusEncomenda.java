package br.com.loja.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Status de uma encomenda personalizada e as transições permitidas a partir de cada um.
 * <pre>
 * SOLICITADA ─► EM_ANALISE ─► ORCADA ─► APROVADA_PELO_CLIENTE ─► AGUARDANDO_SINAL ─► SINAL_PAGO
 *     │             │           │  ▲                                                     │ (automático)
 *     └─────────────┴──► ORCADA │  └ (novo orçamento)                                    ▼
 *                               └──► EM_ANALISE                 CONCLUIDA ◄─ ENVIADA ◄─ PRONTA ◄─ EM_PRODUCAO ◄─ NA_FILA
 *                                                                   ▲                    │
 *                                                                   └────────────────────┘ (retirada em mãos)
 * RECUSADA: até o orçamento ser aprovado. CANCELADA: de qualquer status até EM_PRODUCAO.
 * CONCLUIDA, RECUSADA e CANCELADA são finais.
 * </pre>
 */
public enum StatusEncomenda {

    SOLICITADA,
    EM_ANALISE,
    ORCADA,
    APROVADA_PELO_CLIENTE,
    AGUARDANDO_SINAL,
    SINAL_PAGO,
    NA_FILA,
    EM_PRODUCAO,
    PRONTA,
    ENVIADA,
    CONCLUIDA,
    RECUSADA,
    CANCELADA;

    public Set<StatusEncomenda> proximosPermitidos() {
        return switch (this) {
            case SOLICITADA -> EnumSet.of(EM_ANALISE, ORCADA, RECUSADA, CANCELADA);
            case EM_ANALISE -> EnumSet.of(ORCADA, RECUSADA, CANCELADA);
            case ORCADA -> EnumSet.of(ORCADA, EM_ANALISE, APROVADA_PELO_CLIENTE, RECUSADA, CANCELADA);
            case APROVADA_PELO_CLIENTE -> EnumSet.of(AGUARDANDO_SINAL, CANCELADA);
            case AGUARDANDO_SINAL -> EnumSet.of(SINAL_PAGO, CANCELADA);
            case SINAL_PAGO -> EnumSet.of(NA_FILA, CANCELADA);
            case NA_FILA -> EnumSet.of(EM_PRODUCAO, CANCELADA);
            case EM_PRODUCAO -> EnumSet.of(PRONTA, CANCELADA);
            case PRONTA -> EnumSet.of(ENVIADA, CONCLUIDA);
            case ENVIADA -> EnumSet.of(CONCLUIDA);
            case CONCLUIDA, RECUSADA, CANCELADA -> EnumSet.noneOf(StatusEncomenda.class);
        };
    }

    public boolean podeIrPara(StatusEncomenda novo) {
        return proximosPermitidos().contains(novo);
    }

    public boolean isFinal() {
        return proximosPermitidos().isEmpty();
    }
}
