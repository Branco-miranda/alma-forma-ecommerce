-- Pedidos da loja (checkout como convidado). Pagamento real chega depois: por ora o admin marca
-- o pedido como pago.

-- ===== Configurações de frete, prazo e reserva =====

ALTER TABLE configuracoes
    -- Frete manual por ora: um valor e um prazo para todo o Brasil (até integrar o Melhor Envio).
    ADD COLUMN frete_valor                 NUMERIC(12, 2) NOT NULL DEFAULT 25.00,
    ADD COLUMN frete_prazo_dias            INTEGER        NOT NULL DEFAULT 7,
    -- Dias úteis para embalar e postar um item de pronta entrega.
    ADD COLUMN preparo_pronta_entrega_dias INTEGER        NOT NULL DEFAULT 1,
    -- Tempo para pagar antes de o pedido ser cancelado e o estoque reservado voltar.
    ADD COLUMN expiracao_reserva_minutos   INTEGER        NOT NULL DEFAULT 30,
    ADD CONSTRAINT ck_configuracoes_frete CHECK (frete_valor >= 0 AND frete_prazo_dias >= 0),
    ADD CONSTRAINT ck_configuracoes_preparo CHECK (preparo_pronta_entrega_dias >= 0),
    ADD CONSTRAINT ck_configuracoes_expiracao CHECK (expiracao_reserva_minutos BETWEEN 5 AND 10080);

-- ===== Pedidos =====

CREATE TABLE pedidos (
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- Token aleatório (256 bits) do link público de acompanhamento.
    token                 VARCHAR(64)              NOT NULL,
    status                VARCHAR(30)              NOT NULL DEFAULT 'AGUARDANDO_PAGAMENTO',
    cliente_nome          VARCHAR(120)             NOT NULL,
    cliente_email         VARCHAR(254)             NOT NULL,
    cliente_whatsapp      VARCHAR(30)              NOT NULL,
    -- Endereço de entrega.
    cep                   VARCHAR(8)               NOT NULL,
    logradouro            VARCHAR(200)             NOT NULL,
    numero                VARCHAR(20)              NOT NULL,
    complemento           VARCHAR(100),
    bairro                VARCHAR(100)             NOT NULL,
    cidade                VARCHAR(100)             NOT NULL,
    uf                    CHAR(2)                  NOT NULL,
    -- Valores gravados no momento da compra (não mudam se o preço do produto mudar depois).
    subtotal              NUMERIC(12, 2)           NOT NULL,
    frete_valor           NUMERIC(12, 2)           NOT NULL,
    frete_prazo_dias      INTEGER                  NOT NULL,
    prazo_producao_dias   INTEGER                  NOT NULL,
    total                 NUMERIC(12, 2)           NOT NULL,
    data_estimada_entrega DATE                     NOT NULL,
    -- Até quando o pedido pode ser pago; depois disso é cancelado e a reserva volta ao estoque.
    pagar_ate             TIMESTAMP WITH TIME ZONE,
    codigo_rastreio       VARCHAR(60),
    criado_em             TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atualizado_em         TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_pedidos_token UNIQUE (token),
    CONSTRAINT ck_pedidos_status CHECK (status IN ('AGUARDANDO_PAGAMENTO', 'PAGO', 'EM_PRODUCAO',
        'PRONTO_PARA_ENVIO', 'ENVIADO', 'ENTREGUE', 'CANCELADO')),
    CONSTRAINT ck_pedidos_valores CHECK (subtotal >= 0 AND frete_valor >= 0 AND total >= 0
        AND frete_prazo_dias >= 0 AND prazo_producao_dias >= 0),
    CONSTRAINT ck_pedidos_uf CHECK (uf ~ '^[A-Z]{2}$'),
    CONSTRAINT ck_pedidos_cep CHECK (cep ~ '^[0-9]{8}$')
);

CREATE INDEX ix_pedidos_status_criado_em ON pedidos (status, criado_em DESC);
CREATE INDEX ix_pedidos_email_criado_em ON pedidos (cliente_email, criado_em);
-- Atende a rotina que cancela pedidos vencidos.
CREATE INDEX ix_pedidos_pagar_ate ON pedidos (pagar_ate) WHERE status = 'AGUARDANDO_PAGAMENTO';

CREATE TABLE pedidos_itens (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pedido_id           BIGINT         NOT NULL REFERENCES pedidos (id) ON DELETE CASCADE,
    -- Se a variante for excluída do catálogo, o histórico do pedido continua (com os dados copiados abaixo).
    variante_id         BIGINT         REFERENCES variantes (id) ON DELETE SET NULL,
    sku                 VARCHAR(60)    NOT NULL,
    produto_nome        VARCHAR(200)   NOT NULL,
    variante_nome       VARCHAR(120)   NOT NULL,
    disponibilidade     VARCHAR(20)    NOT NULL,
    prazo_producao_dias INTEGER,
    quantidade          INTEGER        NOT NULL,
    preco_unitario      NUMERIC(12, 2) NOT NULL,
    subtotal            NUMERIC(12, 2) NOT NULL,
    -- Quantas peças prontas foram tiradas do estoque para este item (devolvidas se o pedido for cancelado).
    estoque_reservado   INTEGER        NOT NULL DEFAULT 0,
    CONSTRAINT ck_pedidos_itens_valores CHECK (quantidade > 0 AND preco_unitario >= 0 AND subtotal >= 0
        AND estoque_reservado >= 0 AND estoque_reservado <= quantidade),
    CONSTRAINT ck_pedidos_itens_disponibilidade CHECK (disponibilidade IN ('EM_ESTOQUE', 'SOB_ENCOMENDA'))
);

CREATE INDEX ix_pedidos_itens_pedido ON pedidos_itens (pedido_id);

CREATE TABLE pedidos_historico (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pedido_id  BIGINT                   NOT NULL REFERENCES pedidos (id) ON DELETE CASCADE,
    status     VARCHAR(30)              NOT NULL,
    -- E-mail do admin, "cliente" ou "sistema".
    autor      VARCHAR(254)             NOT NULL,
    observacao VARCHAR(500),
    criado_em  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX ix_pedidos_historico_pedido ON pedidos_historico (pedido_id, criado_em);

-- ===== Fila de produção: itens sob encomenda de pedidos pagos =====

ALTER TABLE fila_producao
    ADD COLUMN pedido_id BIGINT REFERENCES pedidos (id) ON DELETE CASCADE,
    -- Item de pedido é sempre uma variante do catálogo (com quantidade).
    ADD CONSTRAINT ck_fila_producao_pedido CHECK (pedido_id IS NULL OR variante_id IS NOT NULL);

CREATE INDEX ix_fila_producao_pedido ON fila_producao (pedido_id);

-- ===== Funil de compra (só contagens, sem nenhum dado pessoal) =====

CREATE TABLE funil_contagens (
    dia        DATE        NOT NULL,
    etapa      VARCHAR(30) NOT NULL,
    quantidade BIGINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (dia, etapa),
    CONSTRAINT ck_funil_etapa CHECK (etapa IN ('PRODUTO_VISTO', 'CARRINHO_ADICIONADO', 'CHECKOUT_INICIADO',
        'PEDIDO_CRIADO', 'PEDIDO_PAGO'))
);
