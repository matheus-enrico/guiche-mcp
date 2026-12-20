# #3 Entrar pelo Claude Code com login no Keycloak

- Os metadados RFC 9728 passaram a informar o servidor de autorização (`KEYCLOAK_ISSUER`) e os escopos `contas:ler` e `extrato:ler`. Respondem sem token em `/.well-known/oauth-protected-resource` e em `/.well-known/oauth-protected-resource/mcp`.
- No realm, entraram o escopo `extrato:ler` e o cliente público `claude-code`: PKCE S256, sem login direto, retorno só em `http://localhost:8765/callback`.
- O README novo ensina a rodar, a configurar o Keycloak e a conectar com `claude mcp add --client-id claude-code --callback-port 8765`.
- O teste do login completo segue o formulário do Keycloak sem navegador (`NavegadorDeTeste`). Os cookies do Keycloak são `Secure`, e o gerenciador de cookies do Java não os manda por http: o teste os guarda como o navegador faz.
- Nenhuma volta para o DEV.
- O CLIENTE isolado não recebe o README. A documentação fica com o MAESTRO e o REVIEW.
