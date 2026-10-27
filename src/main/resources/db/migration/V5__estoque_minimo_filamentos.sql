-- Estoque mínimo por filamento: o painel avisa quando o rolo fica abaixo dele.
-- Padrão de 250 g; cores muito usadas podem ter um mínimo maior.
ALTER TABLE filamentos
    ADD COLUMN estoque_minimo_gramas NUMERIC(12, 2) NOT NULL DEFAULT 250.00,
    ADD CONSTRAINT ck_filamentos_estoque_minimo CHECK (estoque_minimo_gramas >= 0);
