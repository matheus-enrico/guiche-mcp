# Erros da biblioteca MCP mostram detalhe técnico

- **Erro:** pedido malformado em `/mcp` devolvia a exceção Java inteira, com stack trace. Alguns erros com HTTP 200 mostravam nome de classe ou repetiam o texto enviado.
- **Causa:** a biblioteca MCP põe a própria exceção no corpo da resposta, fora do alcance do `@RestControllerAdvice`.
- **Como evitar:** o tratamento fica em `ErrosMcp`, no pacote `config`, e vale para todo erro do protocolo. Ferramenta nova ganha teste de pedido malformado, como em `PedidoMalformadoTests`.
- **Limite que ficou:** `tools/call` sem `params`, ou com `arguments` que não é objeto, responde HTTP 500, com mensagem limpa.
