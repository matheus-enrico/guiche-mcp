CREATE TABLE pessoa (
    id uuid PRIMARY KEY -- o sub do token
);

CREATE TABLE conta (
    numero varchar(20) PRIMARY KEY,
    pessoa_id uuid NOT NULL REFERENCES pessoa (id),
    tipo varchar(20) NOT NULL CHECK (tipo IN ('corrente', 'poupança'))
);

CREATE INDEX conta_pessoa_id ON conta (pessoa_id);
