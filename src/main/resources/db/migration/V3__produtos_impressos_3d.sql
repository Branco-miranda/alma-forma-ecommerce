-- Alma Forma: produtos impressos em 3D.
-- Remove os campos da antiga ideia de dropshipping e adiciona peças, variantes de cor,
-- filamentos, componentes comprados, configurações de custo e fila de produção.

-- ===== Produtos =====

-- O custo deixa de ser digitado: passa a ser calculado por variante (ver CalculadoraDeCusto).
ALTER TABLE produtos DROP CONSTRAINT ck_produtos_custo;
ALTER TABLE produtos
    DROP COLUMN custo,
    DROP COLUMN fornecedor,
    DROP COLUMN link_fornecedor,
    DROP COLUMN sku_fornecedor;

ALTER TABLE produtos
    ADD COLUMN disponibilidade     VARCHAR(20)    NOT NULL DEFAULT 'EM_ESTOQUE',
    ADD COLUMN prazo_producao_dias INTEGER,
    -- Interno: nunca aparece na API pública.
    ADD COLUMN observacoes_preparo TEXT,
    ADD COLUMN tempo_montagem_min  INTEGER        NOT NULL DEFAULT 0,
    ADD COLUMN custo_embalagem     NUMERIC(12, 2) NOT NULL DEFAULT 0,
    -- Origem do modelo 3D (interno).
    ADD COLUMN origem_modelo       VARCHAR(20)    NOT NULL DEFAULT 'PROPRIO',
    ADD COLUMN tipo_licenca        VARCHAR(120),
    ADD COLUMN link_modelo         VARCHAR(2048),
    ADD COLUMN credito_autor       VARCHAR(200),
    ADD CONSTRAINT ck_produtos_disponibilidade CHECK (disponibilidade IN ('EM_ESTOQUE', 'SOB_ENCOMENDA')),
    -- Produto sob encomenda precisa informar em quantos dias fica pronto.
    ADD CONSTRAINT ck_produtos_prazo_sob_encomenda
        CHECK (disponibilidade <> 'SOB_ENCOMENDA' OR prazo_producao_dias IS NOT NULL),
    ADD CONSTRAINT ck_produtos_prazo_positivo CHECK (prazo_producao_dias IS NULL OR prazo_producao_dias > 0),
    ADD CONSTRAINT ck_produtos_tempo_montagem CHECK (tempo_montagem_min >= 0),
    ADD CONSTRAINT ck_produtos_custo_embalagem CHECK (custo_embalagem >= 0),
    ADD CONSTRAINT ck_produtos_origem_modelo CHECK (origem_modelo IN ('PROPRIO', 'LICENCA_LIVRE', 'COMPRADO'));

-- ===== Filamentos (estoque de material) =====

CREATE TABLE filamentos (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome           VARCHAR(120)             NOT NULL,
    material       VARCHAR(40)              NOT NULL,
    cor            VARCHAR(60)              NOT NULL,
    preco_kg       NUMERIC(12, 2)           NOT NULL,
    -- Gramas com 2 casas: peças pequenas usam frações de grama.
    estoque_gramas NUMERIC(12, 2)           NOT NULL DEFAULT 0,
    criado_em      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atualizado_em  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_filamentos_nome UNIQUE (nome),
    CONSTRAINT ck_filamentos_preco_kg CHECK (preco_kg >= 0),
    -- Última linha de defesa: a produção nunca pode deixar o estoque negativo.
    CONSTRAINT ck_filamentos_estoque CHECK (estoque_gramas >= 0)
);

-- ===== Peças de cada produto =====

CREATE TABLE pecas (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    produto_id          BIGINT                   NOT NULL REFERENCES produtos (id) ON DELETE CASCADE,
    nome                VARCHAR(120)             NOT NULL,
    quantidade          INTEGER                  NOT NULL,
    tempo_impressao_min INTEGER                  NOT NULL,
    gramas              NUMERIC(10, 2)           NOT NULL,
    largura_mm          NUMERIC(7, 2)            NOT NULL,
    profundidade_mm     NUMERIC(7, 2)            NOT NULL,
    altura_mm           NUMERIC(7, 2)            NOT NULL,
    criado_em           TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_pecas_quantidade CHECK (quantidade > 0),
    CONSTRAINT ck_pecas_tempo CHECK (tempo_impressao_min >= 0),
    CONSTRAINT ck_pecas_gramas CHECK (gramas >= 0),
    CONSTRAINT ck_pecas_dimensoes CHECK (largura_mm > 0 AND profundidade_mm > 0 AND altura_mm > 0)
);

CREATE INDEX ix_pecas_produto ON pecas (produto_id);

-- ===== Variantes de cor (1 a 3 por produto; o limite é aplicado pela aplicação) =====

CREATE TABLE variantes (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    produto_id    BIGINT                   NOT NULL REFERENCES produtos (id) ON DELETE CASCADE,
    nome          VARCHAR(120)             NOT NULL,
    sku           VARCHAR(60)              NOT NULL,
    -- Peças prontas (já impressas e montadas) desta variante.
    estoque       INTEGER                  NOT NULL DEFAULT 0,
    criado_em     TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atualizado_em TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_variantes_sku UNIQUE (sku),
    CONSTRAINT uk_variantes_produto_nome UNIQUE (produto_id, nome),
    CONSTRAINT ck_variantes_estoque CHECK (estoque >= 0)
);

CREATE INDEX ix_variantes_produto ON variantes (produto_id);

-- Qual filamento (cor) cada peça usa em cada variante. Sem AMS: uma cor por peça.
CREATE TABLE variantes_filamentos (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    variante_id  BIGINT NOT NULL REFERENCES variantes (id) ON DELETE CASCADE,
    peca_id      BIGINT NOT NULL REFERENCES pecas (id) ON DELETE CASCADE,
    -- Sem cascade: não se exclui um filamento que alguma variante usa.
    filamento_id BIGINT NOT NULL REFERENCES filamentos (id),
    CONSTRAINT uk_variantes_filamentos_peca UNIQUE (variante_id, peca_id)
);

CREATE INDEX ix_variantes_filamentos_filamento ON variantes_filamentos (filamento_id);

-- ===== Componentes comprados prontos (ímãs, lâmpadas, argolas...) =====

CREATE TABLE componentes (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    produto_id     BIGINT                   NOT NULL REFERENCES produtos (id) ON DELETE CASCADE,
    nome           VARCHAR(120)             NOT NULL,
    -- Decimal para permitir, por exemplo, 1,5 m de fio.
    quantidade     NUMERIC(10, 2)           NOT NULL,
    custo_unitario NUMERIC(12, 2)           NOT NULL,
    criado_em      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_componentes_quantidade CHECK (quantidade > 0),
    CONSTRAINT ck_componentes_custo CHECK (custo_unitario >= 0)
);

CREATE INDEX ix_componentes_produto ON componentes (produto_id);

-- ===== Configurações de custo (uma única linha, id = 1) =====

CREATE TABLE configuracoes (
    id                      INTEGER PRIMARY KEY,
    potencia_media_w        NUMERIC(8, 2)            NOT NULL,
    preco_kwh               NUMERIC(12, 2)           NOT NULL,
    volume_largura_mm       NUMERIC(7, 2)            NOT NULL,
    volume_profundidade_mm  NUMERIC(7, 2)            NOT NULL,
    volume_altura_mm        NUMERIC(7, 2)            NOT NULL,
    valor_hora_maquina      NUMERIC(12, 2)           NOT NULL,
    valor_hora_mao_de_obra  NUMERIC(12, 2)           NOT NULL,
    -- Percentuais guardados como número de 0 a 100 (10.00 = 10%).
    percentual_falhas       NUMERIC(5, 2)            NOT NULL,
    percentual_imposto      NUMERIC(5, 2)            NOT NULL,
    percentual_taxa         NUMERIC(5, 2)            NOT NULL,
    margem_alvo             NUMERIC(5, 2)            NOT NULL,
    atualizado_em           TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_configuracoes_linha_unica CHECK (id = 1),
    CONSTRAINT ck_configuracoes_positivos CHECK (
        potencia_media_w > 0 AND preco_kwh >= 0
        AND volume_largura_mm > 0 AND volume_profundidade_mm > 0 AND volume_altura_mm > 0
        AND valor_hora_maquina >= 0 AND valor_hora_mao_de_obra >= 0),
    CONSTRAINT ck_configuracoes_percentuais CHECK (
        percentual_falhas BETWEEN 0 AND 100 AND percentual_imposto BETWEEN 0 AND 100
        AND percentual_taxa BETWEEN 0 AND 100 AND margem_alvo BETWEEN 0 AND 100),
    -- Senão o preço sugerido (custo / (1 - margem - imposto - taxa)) dividiria por zero ou ficaria negativo.
    CONSTRAINT ck_configuracoes_soma_percentuais CHECK (margem_alvo + percentual_imposto + percentual_taxa < 100)
);

-- Potência (80 W), kWh (R$ 0,90) e volume (A1 mini: 180 mm) vêm da especificação.
-- Os demais são valores iniciais de exemplo: ajuste em PUT /api/admin/configuracoes.
INSERT INTO configuracoes (id, potencia_media_w, preco_kwh, volume_largura_mm, volume_profundidade_mm,
                           volume_altura_mm, valor_hora_maquina, valor_hora_mao_de_obra, percentual_falhas,
                           percentual_imposto, percentual_taxa, margem_alvo)
VALUES (1, 80.00, 0.90, 180.00, 180.00, 180.00, 1.50, 20.00, 10.00, 6.00, 5.00, 30.00);

-- ===== Fila de produção =====

CREATE TABLE fila_producao (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    variante_id BIGINT                   NOT NULL REFERENCES variantes (id) ON DELETE CASCADE,
    quantidade  INTEGER                  NOT NULL,
    origem      VARCHAR(20)              NOT NULL,
    posicao     INTEGER                  NOT NULL,
    criado_em   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_fila_producao_quantidade CHECK (quantidade > 0),
    CONSTRAINT ck_fila_producao_origem CHECK (origem IN ('ESTOQUE', 'ENCOMENDA', 'PEDIDO'))
);

CREATE INDEX ix_fila_producao_posicao ON fila_producao (posicao);
