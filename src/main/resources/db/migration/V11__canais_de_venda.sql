-- Preparo para marketplaces: canais de venda (site, Mercado Livre, Shopee) com comissão e taxa por venda,
-- preço por canal digitado por produto e estoque enviado aos canais para itens sob encomenda.

-- ===== Canais de venda =====

CREATE TABLE canais_venda (
    canal               VARCHAR(20) PRIMARY KEY,
    -- % sobre o preço de venda (0 a 100), como os outros percentuais.
    comissao_percentual NUMERIC(5, 2)            NOT NULL,
    -- Valor fixo cobrado por unidade vendida.
    taxa_fixa           NUMERIC(12, 2)           NOT NULL,
    atualizado_em       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_canais_venda_canal CHECK (canal IN ('SITE', 'MERCADO_LIVRE', 'SHOPEE')),
    CONSTRAINT ck_canais_venda_comissao CHECK (comissao_percentual >= 0 AND comissao_percentual < 100),
    CONSTRAINT ck_canais_venda_taxa_fixa CHECK (taxa_fixa >= 0)
);

-- O site herda a "% de taxa" das configurações (taxa do Mercado Pago), que sai de lá logo abaixo.
-- Mercado Livre e Shopee: valores de EXEMPLO (as tarifas mudam por categoria e tipo de anúncio);
-- ajuste no painel antes de usar.
INSERT INTO canais_venda (canal, comissao_percentual, taxa_fixa)
SELECT 'SITE', percentual_taxa, 0 FROM configuracoes WHERE id = 1;
INSERT INTO canais_venda (canal, comissao_percentual, taxa_fixa)
VALUES ('MERCADO_LIVRE', 14.00, 6.50),
       ('SHOPEE', 20.00, 4.00);

-- ===== A taxa das configurações vira a do canal Site =====

-- Remover a coluna apagaria também as restrições que a citam (inclusive as conferências dos outros
-- percentuais), então elas são recriadas sem a taxa. A soma com a comissão de cada canal é conferida
-- pela aplicação (ConfiguracaoService), porque um CHECK não enxerga outra tabela.
ALTER TABLE configuracoes
    DROP CONSTRAINT ck_configuracoes_soma_percentuais,
    DROP CONSTRAINT ck_configuracoes_percentuais,
    DROP COLUMN percentual_taxa,
    ADD CONSTRAINT ck_configuracoes_percentuais CHECK (
        percentual_falhas BETWEEN 0 AND 100 AND percentual_imposto BETWEEN 0 AND 100
        AND margem_alvo BETWEEN 0 AND 100),
    ADD CONSTRAINT ck_configuracoes_soma_percentuais CHECK (margem_alvo + percentual_imposto < 100);

-- ===== Estoque enviado aos canais para itens sob encomenda =====

-- Os marketplaces só vendem com estoque acima de zero; sob encomenda não há peça pronta, então vai
-- este número fixo (e o prazo de produção como dias de preparo).
ALTER TABLE configuracoes
    ADD COLUMN estoque_canais_sob_encomenda INTEGER NOT NULL DEFAULT 10,
    ADD CONSTRAINT ck_configuracoes_estoque_canais CHECK (estoque_canais_sob_encomenda BETWEEN 0 AND 9999);

-- ===== Preço de cada produto nos marketplaces =====

-- O preço do site continua sendo produtos.preco_venda. Sem linha aqui, vale o preço sugerido do canal.
CREATE TABLE precos_canal (
    produto_id BIGINT         NOT NULL REFERENCES produtos (id) ON DELETE CASCADE,
    canal      VARCHAR(20)    NOT NULL,
    preco      NUMERIC(12, 2) NOT NULL,
    PRIMARY KEY (produto_id, canal),
    CONSTRAINT ck_precos_canal_canal CHECK (canal IN ('MERCADO_LIVRE', 'SHOPEE')),
    CONSTRAINT ck_precos_canal_preco CHECK (preco > 0)
);
