ALTER TABLE conta ADD COLUMN saldo_centavos bigint NOT NULL DEFAULT 0;
-- O 0 é só para as contas que já existiam: conta nova tem de informar o saldo.
ALTER TABLE conta ALTER COLUMN saldo_centavos DROP DEFAULT;
