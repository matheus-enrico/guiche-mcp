# #2 Listar as contas da pessoa autenticada

- Entrou `listar_contas` em `POST /mcp` (Streamable HTTP, sem sessão), com o token conferido em toda chamada: assinatura, emissor, validade, `aud`, `sub` e escopo.
- Entraram as tabelas `pessoa` e `conta`, e os dados fictícios de Ana e Bia. Ver [[decisoes/0002-identidade-e-dados-ficticios]].
- Volta 1 (CLIENTE): pedido malformado devolvia o stack trace do Java. Ver [[licoes/2026-12-erros-da-biblioteca-mcp]].
- Volta 2 (SEC): o servidor aceitava token destinado a ele e também a outro serviço. Agora o `aud` é só `URL_BANCO/mcp`.
- Ficou para a #3: completar os metadados RFC 9728. O Spring Security já publica uma parte sozinho, sem exigir token.
- Ficou para a #7: falha interna, como banco fora do ar, e o conteúdo do log.
