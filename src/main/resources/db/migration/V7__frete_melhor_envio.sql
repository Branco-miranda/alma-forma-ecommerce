-- Frete calculado pelo Melhor Envio, com tabela fixa por região como reserva e frete grátis opcional.

-- ===== Produtos: peso e medidas do produto JÁ EMBALADO (o que vai para a transportadora) =====

ALTER TABLE produtos
    ADD COLUMN peso_embalado_g          INTEGER,
    ADD COLUMN embalagem_comprimento_cm NUMERIC(5, 1),
    ADD COLUMN embalagem_largura_cm     NUMERIC(5, 1),
    ADD COLUMN embalagem_altura_cm      NUMERIC(5, 1),
    -- Opcionais (produtos antigos não têm), mas, se informados, positivos.
    ADD CONSTRAINT ck_produtos_embalagem CHECK (
        (peso_embalado_g IS NULL OR peso_embalado_g > 0)
        AND (embalagem_comprimento_cm IS NULL OR embalagem_comprimento_cm > 0)
        AND (embalagem_largura_cm IS NULL OR embalagem_largura_cm > 0)
        AND (embalagem_altura_cm IS NULL OR embalagem_altura_cm > 0));

-- ===== Tabela de reserva: um valor e um prazo por região, usados quando o Melhor Envio falhar =====

CREATE TABLE frete_reserva (
    regiao     VARCHAR(20)    PRIMARY KEY,
    valor      NUMERIC(12, 2) NOT NULL,
    prazo_dias INTEGER        NOT NULL,
    CONSTRAINT ck_frete_reserva_regiao CHECK (regiao IN ('SUDESTE', 'SUL', 'CENTRO_OESTE', 'NORDESTE', 'NORTE')),
    CONSTRAINT ck_frete_reserva_valores CHECK (valor >= 0 AND prazo_dias BETWEEN 0 AND 90)
);

-- Começa com o frete fixo que valia para todo o Brasil (etapa 4); ajuste por região no painel.
INSERT INTO frete_reserva (regiao, valor, prazo_dias)
SELECT r.regiao, c.frete_valor, c.frete_prazo_dias
  FROM configuracoes c
 CROSS JOIN (VALUES ('SUDESTE'), ('SUL'), ('CENTRO_OESTE'), ('NORDESTE'), ('NORTE')) AS r (regiao)
 WHERE c.id = 1;

-- O frete fixo único foi substituído pela tabela acima.
ALTER TABLE configuracoes
    DROP CONSTRAINT ck_configuracoes_frete,
    DROP COLUMN frete_valor,
    DROP COLUMN frete_prazo_dias,
    -- Frete grátis acima de um valor de produtos (desligado por padrão).
    ADD COLUMN frete_gratis_ativo BOOLEAN        NOT NULL DEFAULT FALSE,
    ADD COLUMN frete_gratis_acima NUMERIC(12, 2) NOT NULL DEFAULT 200.00,
    ADD CONSTRAINT ck_configuracoes_frete_gratis CHECK (frete_gratis_acima >= 0);

-- ===== Pedidos: qual frete foi escolhido e o pacote usado no cálculo (para emitir a etiqueta) =====

ALTER TABLE pedidos
    -- Ex.: "Correios PAC". Pedidos antigos usavam o frete fixo.
    ADD COLUMN frete_servico         VARCHAR(120) NOT NULL DEFAULT 'Frete fixo',
    -- Código da opção ("me-1" = serviço 1 do Melhor Envio; "reserva" = tabela de reserva).
    ADD COLUMN frete_codigo          VARCHAR(30)  NOT NULL DEFAULT 'reserva',
    ADD COLUMN frete_origem          VARCHAR(20)  NOT NULL DEFAULT 'TABELA_RESERVA',
    ADD COLUMN frete_gratis          BOOLEAN      NOT NULL DEFAULT FALSE,
    ADD COLUMN pacote_peso_g         INTEGER,
    ADD COLUMN pacote_comprimento_cm NUMERIC(6, 1),
    ADD COLUMN pacote_largura_cm     NUMERIC(6, 1),
    ADD COLUMN pacote_altura_cm      NUMERIC(6, 1),
    ADD CONSTRAINT ck_pedidos_frete_origem CHECK (frete_origem IN ('MELHOR_ENVIO', 'TABELA_RESERVA', 'MANUAL'));

-- Os padrões acima só servem para preencher os pedidos antigos; os novos sempre informam os valores.
ALTER TABLE pedidos
    ALTER COLUMN frete_servico DROP DEFAULT,
    ALTER COLUMN frete_codigo DROP DEFAULT,
    ALTER COLUMN frete_origem DROP DEFAULT;
