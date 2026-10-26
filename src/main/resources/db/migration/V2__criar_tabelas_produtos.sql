-- Etapa 2: produtos e suas imagens.
-- A partir daqui os testes também rodam em PostgreSQL (Testcontainers), então usamos
-- recursos próprios dele (ex.: índice único parcial) sem nos preocupar com o H2.

CREATE TABLE produtos (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome            VARCHAR(200)             NOT NULL,
    -- Identificador amigável usado na URL da vitrine (ex.: "fone-bluetooth-x1").
    slug            VARCHAR(200)             NOT NULL,
    descricao       TEXT,
    -- Dinheiro sempre em NUMERIC (decimal exato), nunca em ponto flutuante.
    preco_venda     NUMERIC(12, 2)           NOT NULL,
    custo           NUMERIC(12, 2)           NOT NULL,
    -- Dados do fornecedor: usados para fazer o pedido lá; nunca aparecem na vitrine.
    fornecedor      VARCHAR(120),
    link_fornecedor VARCHAR(2048),
    sku_fornecedor  VARCHAR(120),
    status          VARCHAR(20)              NOT NULL DEFAULT 'RASCUNHO',
    criado_em       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atualizado_em   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    -- A margem (preço - custo) NÃO é gravada: é calculada na aplicação, para nunca ficar desatualizada.
    CONSTRAINT uk_produtos_slug UNIQUE (slug),
    -- As mesmas regras da validação da API, repetidas no banco como última linha de defesa.
    CONSTRAINT ck_produtos_preco_venda CHECK (preco_venda > 0),
    CONSTRAINT ck_produtos_custo CHECK (custo >= 0),
    CONSTRAINT ck_produtos_status CHECK (status IN ('RASCUNHO', 'PUBLICADO'))
);

-- Atende a listagem pública: filtra por status e ordena pelos mais recentes.
CREATE INDEX ix_produtos_status_criado_em ON produtos (status, criado_em DESC);

CREATE TABLE imagens_produto (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- ON DELETE CASCADE: excluir o produto exclui os registros das imagens.
    -- (Os arquivos em si são apagados pelo ProdutoService.)
    produto_id    BIGINT                   NOT NULL REFERENCES produtos (id) ON DELETE CASCADE,
    -- Caminho do arquivo dentro do armazenamento (ex.: "produtos/12/<uuid>.webp"), não a URL:
    -- assim trocar de armazenamento/CDN não exige reescrever o banco.
    chave         VARCHAR(300)             NOT NULL,
    tipo_conteudo VARCHAR(50)              NOT NULL,
    tamanho_bytes BIGINT                   NOT NULL,
    ordem         INTEGER                  NOT NULL,
    principal     BOOLEAN                  NOT NULL DEFAULT FALSE,
    criado_em     TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_imagens_produto_chave UNIQUE (chave)
);

CREATE INDEX ix_imagens_produto_produto_ordem ON imagens_produto (produto_id, ordem);

-- Índice único parcial: garante no banco que cada produto tenha no máximo UMA imagem principal.
CREATE UNIQUE INDEX uk_imagens_produto_principal ON imagens_produto (produto_id) WHERE principal;
