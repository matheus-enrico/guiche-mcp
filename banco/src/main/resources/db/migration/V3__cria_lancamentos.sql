CREATE TABLE lancamento (
    id bigint PRIMARY KEY,
    conta_numero varchar(20) NOT NULL REFERENCES conta (numero),
    data date NOT NULL, -- o dia local, já no fuso da aplicação
    descricao varchar(200) NOT NULL,
    valor_centavos bigint NOT NULL CHECK (valor_centavos > 0),
    direcao varchar(10) NOT NULL CHECK (direcao IN ('entrada', 'saída'))
);

-- A ordem do extrato: por data e, no empate, por identificador.
CREATE INDEX lancamento_extrato ON lancamento (conta_numero, data, id);
