# #6 Continuar o extrato na próxima página

- `ver_extrato` devolve `codigoContinuacao` quando há mais e o aceita de volta. Na última página ele não vem.
- A página parte da data e do id do último lançamento entregue (`PosicaoExtrato`), não de um número de página: um lançamento novo no meio não repete nem pula nada. O índice `lancamento_extrato` da #5 serve, sem migração.
- `CodigoContinuacao` guarda período, data e id, com assinatura HMAC que inclui pessoa e conta. É assinado, não cifrado: dá para ler o que está nele.
- A chave é sorteada a cada início e fica só na memória. Reiniciar, ou usar outra instância, invalida os códigos antigos. Se um dia houver mais de uma instância, a chave tem de vir de variável de ambiente.
- Período junto com o código só vale se for igual ao guardado. O limite não fica no código: vale o de cada pedido.
- Uma mensagem única para toda recusa, para não revelar se a conta existe. O código é conferido antes da conta.
- Nos testes, o laço que segue os códigos falha ao ver repetição; sem isso, um defeito o faria girar sem fim.
- Nada voltou para o DEV. O QA rodou em `claude` desde o início. Continua [[tarefas/5-ver-extrato]].
