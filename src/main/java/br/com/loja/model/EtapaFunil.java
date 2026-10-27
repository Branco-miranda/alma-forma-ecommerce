package br.com.loja.model;

import java.util.EnumSet;
import java.util.Set;

/** Etapas do funil de compra. Só contamos quantas vezes cada uma aconteceu por dia. */
public enum EtapaFunil {

    PRODUTO_VISTO,
    CARRINHO_ADICIONADO,
    CHECKOUT_INICIADO,
    PEDIDO_CRIADO,
    PEDIDO_PAGO;

    /** Etapas que a vitrine pode registrar; as outras só o servidor registra (ao criar e ao pagar o pedido). */
    public static final Set<EtapaFunil> REGISTRAVEIS_PELA_VITRINE =
            EnumSet.of(PRODUTO_VISTO, CARRINHO_ADICIONADO, CHECKOUT_INICIADO);
}
