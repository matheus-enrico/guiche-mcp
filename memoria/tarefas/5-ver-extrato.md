# #5 Consultar o extrato de um período

- `ver_extrato(numero, dataInicial?, dataFinal?, limite?)` pede `extrato:ler`. Ordem: permissão, campos, período, conta.
- `lancamento.data` é `date`, o dia local, e não um instante. O fuso (`FUSO`, padrão `America/Sao_Paulo`) só decide que dia é hoje, pelo `Clock` de `RelogioConfig`, no extrato e na carga.
- Ordem: data e id, os dois decrescentes. A continuação (#6) tem de partir da mesma ordem; o índice `lancamento_extrato` já serve a ela.
- Para saber se há mais, a consulta busca um lançamento além do limite. `aviso` só aparece quando há mais ou quando não houve lançamentos; o texto dele e a descrição da ferramenta mudam quando existir o código de continuação.
- A carga fictícia tem ids fixos e traz as datas para perto de hoje a cada início. Uma página pedida antes de um reinício noutro dia pode não casar com a seguinte.
- O saldo fictício não é a soma dos lançamentos.
- `PessoaAutenticada` (permissão e `sub`) e `CamposMcp` (número, data, limite) servem a todas as ferramentas. Veja [[licoes/2026-12-erros-da-biblioteca-mcp]].
- Nada voltou para o DEV. O QA rodou em `claude` desde o início, por causa das respostas vazias do `agy` na #4.
