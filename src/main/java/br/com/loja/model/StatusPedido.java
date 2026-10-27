package br.com.loja.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Status de um pedido e as transições permitidas.
 * <pre>
 * AGUARDANDO_PAGAMENTO → PAGO → EM_PRODUCAO → PRONTO_PARA_ENVIO → ENVIADO → ENTREGUE
 *                          └──────────────────────┘ (pronta entrega pula a produção)
 * CANCELADO: de qualquer status até PRONTO_PARA_ENVIO (devolve o estoque reservado).
 * ENTREGUE e CANCELADO são finais.
 * </pre>
 */
public enum StatusPedido {

    AGUARDANDO_PAGAMENTO,
    PAGO,
    EM_PRODUCAO,
    PRONTO_PARA_ENVIO,
    ENVIADO,
    ENTREGUE,
    CANCELADO;

    public Set<StatusPedido> proximosPermitidos() {
        return switch (this) {
            case AGUARDANDO_PAGAMENTO -> EnumSet.of(PAGO, CANCELADO);
            case PAGO -> EnumSet.of(EM_PRODUCAO, PRONTO_PARA_ENVIO, CANCELADO);
            case EM_PRODUCAO -> EnumSet.of(PRONTO_PARA_ENVIO, CANCELADO);
            case PRONTO_PARA_ENVIO -> EnumSet.of(ENVIADO, CANCELADO);
            case ENVIADO -> EnumSet.of(ENTREGUE);
            case ENTREGUE, CANCELADO -> EnumSet.noneOf(StatusPedido.class);
        };
    }

    public boolean podeIrPara(StatusPedido novo) {
        return proximosPermitidos().contains(novo);
    }
}
