-- Preparo para produção: dados da empresa no rodapé e nas páginas legais, e atendimento a pedidos de
-- exclusão de dados pessoais (LGPD).

-- ===== Dados da empresa (Configurações do painel) =====

-- Vazios até o admin preencher. O Decreto 7.962/2013 pede nome empresarial, CNPJ, endereço e contato
-- visíveis na loja virtual (ver checklist de pré-lançamento no README).
ALTER TABLE configuracoes
    ADD COLUMN empresa_razao_social VARCHAR(150),
    -- Só letras maiúsculas e números (o CNPJ alfanumérico da Receita vale a partir de julho de 2026).
    ADD COLUMN empresa_cnpj         VARCHAR(14),
    ADD COLUMN empresa_email        VARCHAR(254),
    -- Só números, com DDD (e o 55, se quiser).
    ADD COLUMN empresa_whatsapp     VARCHAR(13),
    ADD COLUMN empresa_endereco     VARCHAR(300),
    ADD CONSTRAINT ck_configuracoes_cnpj CHECK (empresa_cnpj IS NULL OR empresa_cnpj ~ '^[0-9A-Z]{12}[0-9]{2}$'),
    ADD CONSTRAINT ck_configuracoes_whatsapp CHECK (empresa_whatsapp IS NULL OR empresa_whatsapp ~ '^[0-9]{10,13}$');

-- ===== Anonimização a pedido do cliente =====

-- Pedidos e encomendas anonimizados continuam no banco (valores, itens e datas, para a contabilidade), sem
-- nome, e-mail, WhatsApp, endereço e textos livres.
ALTER TABLE pedidos ADD COLUMN anonimizado_em TIMESTAMP WITH TIME ZONE;
ALTER TABLE encomendas ADD COLUMN anonimizado_em TIMESTAMP WITH TIME ZONE;

-- Registro de cada pedido atendido, para a loja poder demonstrar que atendeu. Sem o e-mail do cliente
-- (guardar o e-mail aqui desfaria a anonimização): só quando, quem e quanto foi alterado.
CREATE TABLE solicitacoes_privacidade (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    atendida_em TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atendida_por VARCHAR(254)            NOT NULL,
    pedidos     INTEGER                  NOT NULL,
    encomendas  INTEGER                  NOT NULL,
    imagens     INTEGER                  NOT NULL,
    conversas   INTEGER                  NOT NULL,
    CONSTRAINT ck_solicitacoes_privacidade_contagens CHECK (pedidos >= 0 AND encomendas >= 0 AND imagens >= 0
        AND conversas >= 0)
);
