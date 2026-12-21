# Erros da biblioteca MCP mostram detalhe técnico

- **Erro:** pedido malformado em `/mcp` devolvia a exceção Java inteira, com stack trace. Alguns erros com HTTP 200 mostravam nome de classe ou repetiam o texto enviado.
- **Causa:** a biblioteca MCP põe a própria exceção no corpo da resposta, fora do alcance do `@RestControllerAdvice`.
- **Como evitar:** o tratamento fica em `ErrosMcp`, no pacote `config`, e vale para todo erro do protocolo. Ferramenta nova ganha teste de pedido malformado, como em `PedidoMalformadoTests`.
- **Limite que ficou:** `tools/call` sem `params`, ou com `arguments` que não é objeto, responde HTTP 500, com mensagem limpa.
- **Argumentos:** a biblioteca recusava argumento inválido antes da permissão, em inglês. `ArgumentosMcp` desliga essa validação para todas as ferramentas. Cada ferramenta nova confere a permissão e depois valida os próprios campos, com teste de ausente, nulo, vazio, tipo errado e formato errado.
- **Tipo errado:** `ArgumentosMcp` troca texto de outro tipo por vazio e inteiro de outro tipo por zero; inteiro gigante vira o maior ou o menor `int`. Campo em que zero seja válido, ou de outro tipo (decimal, lista), precisa de tratamento e teste próprios. Data vai como texto e é conferida em `CamposMcp`.
- **Recusa esperada:** desde a #7 é `PedidoRecusadoException`, não `IllegalArgumentException`. Outra exceção vira "Erro interno." em `ErrosInternos`. Veja [[licoes/2026-12-log-repete-o-pedido]].
