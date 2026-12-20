# 0002: de onde vêm a identidade e os dados fictícios

## Decisão
- O `sub` do token vem do atributo `pessoa_id` do usuário no Keycloak, e não do id do usuário.
- `pessoa_id` está declarado no perfil e só o administrador edita.
- Ana, Bia e os dados delas só são carregados quando o host de `URL_BANCO` é `localhost`.

## Motivo
- O id do usuário não pode se repetir entre realms, e o de teste e o da aplicação dividem o mesmo Keycloak. Sem id fixo, o `sub` mudaria a cada montagem e não casaria com os dados fictícios.
- Se a pessoa pudesse editar o atributo, Ana viraria Bia. Com `unmanagedAttributePolicy: ENABLED` isso acontece.
- Amarrar a carga ao endereço protege a produção mesmo se alguém esquecer uma configuração.

## Consequência
- Usuário novo no Keycloak precisa de `pessoa_id`, um UUID. Sem ele, o token sai sem `sub` e é recusado.
- Dado fictício novo entra na mesma carga, nunca em migração do Flyway.
