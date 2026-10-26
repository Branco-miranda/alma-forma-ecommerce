-- Encomendas personalizadas: pedidos fora do catálogo ou com personalização que muda o preço.
-- (Produtos SOB_ENCOMENDA com preço fixo seguem o fluxo normal de pedidos, em outra etapa.)

-- ===== Sinal padrão sugerido nos orçamentos =====

ALTER TABLE configuracoes
    ADD COLUMN percentual_sinal_padrao NUMERIC(5, 2) NOT NULL DEFAULT 50.00,
    ADD CONSTRAINT ck_configuracoes_sinal CHECK (percentual_sinal_padrao > 0 AND percentual_sinal_padrao <= 100);

-- ===== Encomendas =====

CREATE TABLE encomendas (
    id                              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- Token aleatório (256 bits) do link público de acompanhamento. Funciona como senha do cliente.
    token                           VARCHAR(64)              NOT NULL,
    status                          VARCHAR(30)              NOT NULL DEFAULT 'SOLICITADA',
    cliente_nome                    VARCHAR(120)             NOT NULL,
    -- Guardado em minúsculas (normalizado no EncomendaService).
    cliente_email                   VARCHAR(254)             NOT NULL,
    cliente_whatsapp                VARCHAR(30)              NOT NULL,
    -- Opcional; se o produto for excluído, a encomenda continua existindo.
    produto_base_id                 BIGINT                   REFERENCES produtos (id) ON DELETE SET NULL,
    descricao                       TEXT                     NOT NULL,
    personalizacao                  VARCHAR(500),
    cor_desejada                    VARCHAR(120),
    medidas_aproximadas             VARCHAR(200),

    -- Orçamento enviado ao cliente (nulo até orçar).
    orcamento_valor_total           NUMERIC(12, 2),
    orcamento_percentual_sinal      NUMERIC(5, 2),
    orcamento_prazo_dias            INTEGER,
    orcamento_valido_ate            DATE,
    orcamento_observacao            TEXT,
    orcamento_em                    TIMESTAMP WITH TIME ZONE,

    -- Estimativa de custo (interna, nunca vai para o cliente). Os filamentos ficam em outra tabela.
    estimativa_tempo_impressao_min  INTEGER,
    estimativa_tempo_montagem_min   INTEGER,
    estimativa_custo_embalagem      NUMERIC(12, 2),
    estimativa_custo_componentes    NUMERIC(12, 2),

    criado_em                       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atualizado_em                   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_encomendas_token UNIQUE (token),
    CONSTRAINT ck_encomendas_status CHECK (status IN (
        'SOLICITADA', 'EM_ANALISE', 'ORCADA', 'APROVADA_PELO_CLIENTE', 'AGUARDANDO_SINAL', 'SINAL_PAGO',
        'NA_FILA', 'EM_PRODUCAO', 'PRONTA', 'ENVIADA', 'CONCLUIDA', 'RECUSADA', 'CANCELADA')),
    -- O orçamento é gravado inteiro ou não é gravado.
    CONSTRAINT ck_encomendas_orcamento_completo CHECK (
        (orcamento_valor_total IS NULL AND orcamento_percentual_sinal IS NULL AND orcamento_prazo_dias IS NULL
            AND orcamento_valido_ate IS NULL AND orcamento_em IS NULL)
        OR (orcamento_valor_total IS NOT NULL AND orcamento_percentual_sinal IS NOT NULL
            AND orcamento_prazo_dias IS NOT NULL AND orcamento_valido_ate IS NOT NULL AND orcamento_em IS NOT NULL)),
    CONSTRAINT ck_encomendas_orcamento_valores CHECK (
        (orcamento_valor_total IS NULL OR orcamento_valor_total > 0)
        AND (orcamento_percentual_sinal IS NULL OR (orcamento_percentual_sinal > 0 AND orcamento_percentual_sinal <= 100))
        AND (orcamento_prazo_dias IS NULL OR orcamento_prazo_dias > 0)),
    CONSTRAINT ck_encomendas_estimativa CHECK (
        (estimativa_tempo_impressao_min IS NULL OR estimativa_tempo_impressao_min >= 0)
        AND (estimativa_tempo_montagem_min IS NULL OR estimativa_tempo_montagem_min >= 0)
        AND (estimativa_custo_embalagem IS NULL OR estimativa_custo_embalagem >= 0)
        AND (estimativa_custo_componentes IS NULL OR estimativa_custo_componentes >= 0))
);

CREATE INDEX ix_encomendas_status_criado_em ON encomendas (status, criado_em DESC);
-- Atende o limite de criação por e-mail.
CREATE INDEX ix_encomendas_email_criado_em ON encomendas (cliente_email, criado_em);

-- Filamentos e gramas da estimativa de custo.
CREATE TABLE encomendas_filamentos (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    encomenda_id BIGINT         NOT NULL REFERENCES encomendas (id) ON DELETE CASCADE,
    filamento_id BIGINT         NOT NULL REFERENCES filamentos (id),
    gramas       NUMERIC(10, 2) NOT NULL,
    CONSTRAINT uk_encomendas_filamentos UNIQUE (encomenda_id, filamento_id),
    CONSTRAINT ck_encomendas_filamentos_gramas CHECK (gramas > 0)
);

CREATE INDEX ix_encomendas_filamentos_filamento ON encomendas_filamentos (filamento_id);

-- Imagens de referência enviadas pelo cliente (até 3). Ficam fora da pasta pública de imagens.
CREATE TABLE encomendas_imagens (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    encomenda_id  BIGINT                   NOT NULL REFERENCES encomendas (id) ON DELETE CASCADE,
    chave         VARCHAR(300)             NOT NULL,
    tipo_conteudo VARCHAR(50)              NOT NULL,
    tamanho_bytes BIGINT                   NOT NULL,
    criado_em     TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_encomendas_imagens_chave UNIQUE (chave)
);

CREATE INDEX ix_encomendas_imagens_encomenda ON encomendas_imagens (encomenda_id);

-- Histórico de status: o que mudou, quando e quem mudou (e-mail do admin, "cliente" ou "sistema").
CREATE TABLE encomendas_historico (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    encomenda_id BIGINT                   NOT NULL REFERENCES encomendas (id) ON DELETE CASCADE,
    status       VARCHAR(30)              NOT NULL,
    autor        VARCHAR(254)             NOT NULL,
    observacao   VARCHAR(500),
    criado_em    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX ix_encomendas_historico_encomenda ON encomendas_historico (encomenda_id, criado_em);

-- Notas internas do admin (nunca aparecem para o cliente).
CREATE TABLE encomendas_notas (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    encomenda_id BIGINT                   NOT NULL REFERENCES encomendas (id) ON DELETE CASCADE,
    texto        TEXT                     NOT NULL,
    autor        VARCHAR(254)             NOT NULL,
    criado_em    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX ix_encomendas_notas_encomenda ON encomendas_notas (encomenda_id, criado_em);

-- ===== Fila de produção: um item pode ser uma variante do catálogo OU uma encomenda =====

ALTER TABLE fila_producao
    ALTER COLUMN variante_id DROP NOT NULL,
    ADD COLUMN encomenda_id BIGINT REFERENCES encomendas (id) ON DELETE CASCADE,
    ADD CONSTRAINT ck_fila_producao_alvo CHECK ((variante_id IS NULL) <> (encomenda_id IS NULL));

-- Cada encomenda entra na fila no máximo uma vez.
CREATE UNIQUE INDEX uk_fila_producao_encomenda ON fila_producao (encomenda_id) WHERE encomenda_id IS NOT NULL;
