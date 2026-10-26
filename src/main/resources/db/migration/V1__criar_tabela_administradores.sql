-- Administradores do painel. Clientes da loja ficarão em outra tabela (etapa futura),
-- para que uma falha no cadastro público nunca conceda acesso administrativo.
--
-- SQL escrito no padrão ANSI (IDENTITY, TIMESTAMP WITH TIME ZONE, CURRENT_TIMESTAMP)
-- para rodar igual no PostgreSQL e no H2 usado nos testes.
CREATE TABLE administradores (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome       VARCHAR(120)             NOT NULL,
    -- Guardado sempre em minúsculas (normalizado no AdministradorService).
    email      VARCHAR(254)             NOT NULL,
    -- Hash BCrypt (60 caracteres); a senha em texto puro nunca é armazenada.
    senha_hash VARCHAR(100)             NOT NULL,
    -- Permite bloquear um admin sem apagar o registro.
    ativo      BOOLEAN                  NOT NULL DEFAULT TRUE,
    criado_em  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_administradores_email UNIQUE (email)
);
