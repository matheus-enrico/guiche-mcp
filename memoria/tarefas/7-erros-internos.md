# #7 Responder a erros internos sem expor detalhes

- Recusa esperada é `PedidoRecusadoException` (pacote `model`): só ela e a falta de permissão chegam com texto próprio a quem chamou. Qualquer outra exceção numa `@McpTool` vira "Erro interno." em `ErrosInternos`, que registra a falha com `FalhaSemDados` (classe, SQLState, pilha e causas, sem mensagem).
- `TransacaoConfig` guarda o erro original quando desfazer a transação também falha (banco caído).
- Registros que repetem valor ou pedido estão desligados em `application.properties` (Hibernate, Hikari, transação, transporte MCP). O Tomcat fica sem dado do pedido via `TomcatSemDadosDoPedido` (UserDataHelper em NONE).
- `ErroController` responde rota inexistente e erro fora das rotas com JSON fixo, para qualquer Accept. `CorpoJsonNoMcp` recusa com 415 POST /mcp fora de JSON; `PedidoMalformado` dá 400 a Accept ou Content-Type ilegível. Multipart desligado.
- Com o banco fora, a resposta leva até uns 30 s (espera padrão do pool). Não mudou.
- Voltas (4 de 4): QA achou token e conta no log do Tomcat, primeiro no pedido malformado e depois no cookie. O CLIENTE achou a página Whitelabel e 500 em multipart e em Accept inválido. O Semgrep barrou `@RequestMapping` sem método.
- O primeiro QA ficou sem cota no meio e foi recrutado de novo com `claude`.
- Ligada a [[licoes/2026-12-erros-da-biblioteca-mcp]] e [[licoes/2026-12-log-repete-o-pedido]].
