# guiche-mcp

Servidor MCP de estudo e portfólio. Um agente de IA, como o Claude Code, consulta contas em nome da pessoa que entrou no Keycloak, e só as dela.

**Todos os dados são fictícios.** As pessoas, contas e lançamentos são inventados. Nenhuma informação bancária real entra no projeto.

## O que tem aqui
- `banco/`: o servidor, em Java com Spring AI e PostgreSQL. Atende MCP por Streamable HTTP em `/mcp`.
- `keycloak/realm.json`: o realm de teste, com os escopos, os clientes e as pessoas inventadas.
- Ferramentas MCP:
  - `listar_contas`: lista as contas da pessoa. Pede o escopo `contas:ler`.
  - `ver_saldo`: recebe o `numero` de uma delas e devolve o saldo em reais (`{"numero":"1001-1","saldo":"1234.56","moeda":"BRL"}`). Pede `contas:ler`.
  - `ver_extrato`: recebe o `numero` e devolve os lançamentos de um período, do mais recente ao mais antigo. Pede `extrato:ler`. São opcionais `dataInicial` e `dataFinal` (`AAAA-MM-DD`, os dois dias entram; sem elas, os últimos 30 dias, contando hoje) e `limite` (20 se omitido, no máximo 50). `haMais` diz se o período tem mais lançamentos do que os que vieram; se tem, vem também o `codigoContinuacao` ([como continuar](#continuar-um-extrato)).

Quem está pedindo sai sempre do token (`sub`), nunca de um identificador enviado pelo agente. O token tem de ter sido feito exatamente para `URL_BANCO + "/mcp"` (Resource Indicators, RFC 8707) e vale 5 minutos. O servidor confere o token sozinho, sem consultar o Keycloak a cada chamada, então uma revogação só pega quando o token vence.

### Continuar um extrato
Quando `haMais` é verdadeiro, repita o pedido com o mesmo `numero` e o `codigoContinuacao` da última resposta, até `haMais` vir falso. A última página não traz código.

```json
{"numero": "1001-1", "limite": 50}
{"numero": "1001-1", "limite": 50, "codigoContinuacao": "<o código da resposta anterior>"}
```

- **Período:** o código guarda o da primeira página, mesmo que o dia vire. Deixe as datas de fora. Se mandar alguma, ela tem de ser igual à do código; se for diferente, o pedido é recusado.
- **Limite:** não fica no código. Cada página usa o que vier no pedido, ou 20.
- **Lançamentos novos:** a página seguinte parte do último lançamento entregue, então nada se repete nem se perde. Um lançamento gravado depois, num trecho que você já passou, só aparece numa consulta nova.
- **Recusa:** o código só vale para a mesma pessoa, conta e período. Alterado, ou usado fora disso, é recusado com uma mensagem única, que não diz o motivo. O token e a permissão `extrato:ler` são conferidos em cada página.
- **Reinício:** o código é assinado com uma chave sorteada a cada início do servidor, que fica só na memória. Depois de reiniciar, os códigos antigos são recusados: recomece sem o código. Pelo mesmo motivo, um código não vale em outra instância do servidor.

O código não é cifrado. Ele traz as datas do período e a data e o identificador do último lançamento, mas não a pessoa, a conta, a descrição nem o valor.

## Como rodar
Precisa de Docker, Java 21 e Maven. Pela raiz do projeto:

```bash
scripts/aplicacao.sh subir     # sobe PostgreSQL, Keycloak (porta 8180) e o servidor em http://localhost:8080
scripts/aplicacao.sh parar
scripts/verificar.sh           # roda todos os testes
```

O servidor lê a configuração de variáveis de ambiente, que o `scripts/aplicacao.sh` já preenche:

| Variável | O que é |
|---|---|
| `URL_BANCO` | Endereço público do servidor, sem barra no fim. Localmente, `http://localhost:8080`. Os metadados e o recurso aceito no token saem daqui, nunca do `Host` do pedido. |
| `KEYCLOAK_ISSUER` | Endereço do realm, que é o `iss` dos tokens. |
| `DATABASE_URL` | O PostgreSQL do servidor. |
| `FUSO` | Opcional. O fuso horário que decide que dia é hoje no extrato. O padrão é `America/Sao_Paulo`. |

Ana e Bia, com contas e lançamentos, só são carregadas quando `URL_BANCO` aponta para `localhost`. Em produção, elas não existem. As datas dos lançamentos são relativas ao dia em que o servidor subiu, e cada início as atualiza.

## Como o Claude Code descobre onde entrar
1. Uma chamada a `POST /mcp` sem token recebe `401` com `WWW-Authenticate: Bearer resource_metadata="<URL_BANCO>/.well-known/oauth-protected-resource"`.
2. Os metadados (RFC 9728) são públicos e informam o recurso (`<URL_BANCO>/mcp`), o servidor de autorização (o `KEYCLOAK_ISSUER`) e os escopos `contas:ler` e `extrato:ler`. O mesmo conteúdo responde também em `/.well-known/oauth-protected-resource/mcp`.
3. O Claude Code abre o navegador no Keycloak (Authorization Code com PKCE S256 e `resource`), recebe o código em `http://localhost:8765/callback` e troca pelo token.

## Configurar o cliente do Claude Code no Keycloak
O `keycloak/realm.json` já traz o cliente `claude-code`. Para montá-lo à mão em outro Keycloak (Clients → Create client):

| Campo | Valor |
|---|---|
| Client ID | `claude-code` |
| Client authentication | **Off**: cliente público, sem client secret |
| Standard flow | On (Authorization Code) |
| Direct access grants | **Off**: não aceita login só com usuário e senha |
| Implicit flow, Service accounts | Off |
| Valid redirect URIs | exatamente `http://localhost:8765/callback`, e nenhuma outra |
| Advanced → Proof Key for Code Exchange Code Challenge Method | `S256` |
| Client scopes | `basic` e `profile` como Default; `contas:ler` e `extrato:ler` como Optional |

Além do cliente:
- Crie os client scopes `contas:ler` e `extrato:ler`, com "Include in token scope" ligado.
- O Keycloak tem de subir com `--features=resource-indicators`. O cliente `banco` precisa do atributo `resource_url` igual a `<URL_BANCO>/mcp`, e o `claude-code` de um mapper "Audience" com o client `banco` no access token. Sem isso, o token não vale no servidor.
- O scope `basic` tem de pôr o `pessoa_id` do usuário no `sub` (veja o mapper no `realm.json`).
- O token vale 5 minutos (Realm settings → Tokens → Access Token Lifespan).

> **Atenção:** os clientes `testes` e `testes-conta` do `realm.json` aceitam login direto com usuário e senha. Eles servem aos testes e evals e ficam **só no ambiente de teste**: não os crie num Keycloak de verdade.

## Conectar o Claude Code
Com o servidor no ar:

```bash
claude mcp add --transport http --client-id claude-code --callback-port 8765 guiche http://localhost:8080/mcp
```

Depois, dentro do Claude Code, rode `/mcp`, escolha `guiche` e autentique. O navegador abre a tela do Keycloak, e depois do login as ferramentas passam a responder em nome de quem entrou. A porta `8765` tem de estar livre: é a única URI de retorno aceita.

## Experimentar como Ana e Bia
No Keycloak de teste há duas pessoas inventadas. A senha é o próprio nome:

| Login | Senha | Contas |
|---|---|---|
| `ana` | `ana` | 1001-1 (corrente), 1002-2 (poupança) |
| `bia` | `bia` | 2001-1 (corrente) |

Entre como `ana` e peça ao Claude Code para listar suas contas. Para trocar de pessoa, rode `/mcp`, limpe a autenticação do `guiche` e entre como `bia`. Uma nunca vê as contas da outra, mesmo que o agente peça pelo número.
