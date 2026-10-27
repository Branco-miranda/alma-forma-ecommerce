-- Pagamento online (Pix e cartão) pelo checkout hospedado do gateway (Mercado Pago Checkout Pro).
-- A loja nunca vê dados de cartão: guarda só os IDs do gateway, o status e o valor de cada cobrança.

-- ===== Parcelamento no cartão =====

ALTER TABLE configuracoes
    -- Máximo de parcelas oferecido no cartão (1 = só à vista). Quem paga os juros é definido na conta do gateway.
    ADD COLUMN parcelas_maximas INTEGER NOT NULL DEFAULT 1,
    ADD CONSTRAINT ck_configuracoes_parcelas CHECK (parcelas_maximas BETWEEN 1 AND 12);

-- ===== Cobranças =====

-- Uma cobrança é uma tentativa de pagamento aberta no gateway, para um pedido OU para o sinal de uma
-- encomenda. Um pedido pode ter várias (ex.: o cliente trocou de Pix para cartão); só uma deve ser aprovada.
CREATE TABLE cobrancas (
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pedido_id             BIGINT                   REFERENCES pedidos (id) ON DELETE CASCADE,
    encomenda_id          BIGINT                   REFERENCES encomendas (id) ON DELETE CASCADE,
    -- Nossa referência (aleatória) enviada ao gateway como external_reference: liga o pagamento à cobrança.
    referencia            VARCHAR(64)              NOT NULL,
    gateway               VARCHAR(20)              NOT NULL,
    metodo                VARCHAR(10)              NOT NULL,
    valor                 NUMERIC(12, 2)           NOT NULL,
    status                VARCHAR(20)              NOT NULL DEFAULT 'PENDENTE',
    -- Motivo informado pelo gateway (ex.: cc_rejected_insufficient_amount). Nunca é dado do pagador.
    status_detalhe        VARCHAR(80),
    -- ID da página de pagamento (preferência do Checkout Pro) e o endereço para onde o cliente vai.
    checkout_id           VARCHAR(100),
    url_pagamento         VARCHAR(500),
    -- ID do pagamento no gateway (chega pela notificação ou pela volta do cliente).
    pagamento_id          VARCHAR(40),
    pagar_ate             TIMESTAMP WITH TIME ZONE NOT NULL,
    aprovado_em           TIMESTAMP WITH TIME ZONE,
    -- Reembolso feito no painel do gateway e registrado à mão pelo admin.
    reembolso_valor       NUMERIC(12, 2),
    reembolso_observacao  VARCHAR(500),
    reembolsado_por       VARCHAR(254),
    reembolsado_em        TIMESTAMP WITH TIME ZONE,
    criado_em             TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atualizado_em         TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_cobrancas_referencia UNIQUE (referencia),
    CONSTRAINT ck_cobrancas_alvo CHECK ((pedido_id IS NULL) <> (encomenda_id IS NULL)),
    CONSTRAINT ck_cobrancas_gateway CHECK (gateway IN ('MERCADO_PAGO')),
    CONSTRAINT ck_cobrancas_metodo CHECK (metodo IN ('PIX', 'CARTAO')),
    CONSTRAINT ck_cobrancas_status CHECK (status IN ('PENDENTE', 'EM_ANALISE', 'APROVADA', 'RECUSADA', 'EXPIRADA',
        'CANCELADA', 'DIVERGENTE', 'REEMBOLSADA', 'CONTESTADA')),
    CONSTRAINT ck_cobrancas_valor CHECK (valor > 0),
    CONSTRAINT ck_cobrancas_reembolso CHECK (
        (reembolso_valor IS NULL AND reembolsado_por IS NULL AND reembolsado_em IS NULL)
        OR (reembolso_valor > 0 AND reembolso_valor <= valor AND reembolsado_por IS NOT NULL AND reembolsado_em IS NOT NULL))
);

CREATE INDEX ix_cobrancas_pedido ON cobrancas (pedido_id, id) WHERE pedido_id IS NOT NULL;
CREATE INDEX ix_cobrancas_encomenda ON cobrancas (encomenda_id, id) WHERE encomenda_id IS NOT NULL;
-- Um pagamento do gateway pertence a no máximo uma cobrança.
CREATE UNIQUE INDEX uk_cobrancas_pagamento ON cobrancas (pagamento_id) WHERE pagamento_id IS NOT NULL;
