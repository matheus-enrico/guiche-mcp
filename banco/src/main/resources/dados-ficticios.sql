-- Ana e Bia são inventadas. Os ids são os pessoa_id de keycloak/realm.json.
INSERT INTO pessoa (id) VALUES
    ('11111111-1111-4111-8111-111111111111'),
    ('22222222-2222-4222-8222-222222222222')
ON CONFLICT DO NOTHING;

INSERT INTO conta (numero, pessoa_id, tipo) VALUES
    ('1001-1', '11111111-1111-4111-8111-111111111111', 'corrente'),
    ('1002-2', '11111111-1111-4111-8111-111111111111', 'poupança'),
    ('2001-1', '22222222-2222-4222-8222-222222222222', 'corrente')
ON CONFLICT DO NOTHING;
