-- Ana e Bia são inventadas. Os ids são os pessoa_id de keycloak/realm.json.
INSERT INTO pessoa (id) VALUES
    ('11111111-1111-4111-8111-111111111111'),
    ('22222222-2222-4222-8222-222222222222')
ON CONFLICT DO NOTHING;

INSERT INTO conta (numero, pessoa_id, tipo, saldo_centavos) VALUES
    ('1001-1', '11111111-1111-4111-8111-111111111111', 'corrente', 123456),
    ('1002-2', '11111111-1111-4111-8111-111111111111', 'poupança', 500007),
    ('2001-1', '22222222-2222-4222-8222-222222222222', 'corrente', 98765)
-- Um banco criado antes de existir saldo tem estas contas com 0.
ON CONFLICT (numero) DO UPDATE SET saldo_centavos = excluded.saldo_centavos;

-- Os ids são fixos: reiniciar não duplica, só traz as datas para perto do dia da carga (banco.hoje), para os últimos
-- 30 dias nunca ficarem vazios num banco antigo. O id cresce com a data, como num extrato de verdade.
-- 1001-1: dois lançamentos em cada um dos últimos 30 dias, para passar do limite de 50 e ter empates de data.
INSERT INTO lancamento (id, conta_numero, data, descricao, valor_centavos, direcao)
SELECT 1000 + n, '1001-1', current_setting('banco.hoje')::date - (60 - n) / 2,
    CASE WHEN n % 10 = 0 THEN 'Pix recebido'
        ELSE (ARRAY['Mercado', 'Padaria', 'Farmácia', 'Ônibus', 'Restaurante', 'Livraria', 'Cinema'])[1 + n % 7] END,
    CASE WHEN n % 10 = 0 THEN 25000 ELSE 1000 END + n * 137,
    CASE WHEN n % 10 = 0 THEN 'entrada' ELSE 'saída' END
FROM generate_series(1, 60) AS n
ON CONFLICT (id) DO UPDATE SET data = excluded.data;

INSERT INTO lancamento (id, conta_numero, data, descricao, valor_centavos, direcao)
SELECT id, conta, current_setting('banco.hoje')::date - dias, descricao, centavos, direcao
FROM (VALUES
    (901, '1001-1', 45, 'Salário', 350000, 'entrada'),
    (902, '1001-1', 40, 'Aluguel', 120000, 'saída'),
    (2001, '1002-2', 35, 'Depósito', 50000, 'entrada'),
    (2002, '1002-2', 12, 'Rendimento', 1234, 'entrada'),
    (2003, '1002-2', 5, 'Resgate', 20000, 'saída'),
    (3001, '2001-1', 38, 'Salário', 280000, 'entrada'),
    (3002, '2001-1', 20, 'Conta de luz', 15790, 'saída'),
    (3003, '2001-1', 8, 'Pix recebido', 4500, 'entrada'),
    (3004, '2001-1', 8, 'Mercado', 23415, 'saída'),
    (3005, '2001-1', 0, 'Padaria', 1890, 'saída')
) AS exemplo (id, conta, dias, descricao, centavos, direcao)
ON CONFLICT (id) DO UPDATE SET data = excluded.data;
