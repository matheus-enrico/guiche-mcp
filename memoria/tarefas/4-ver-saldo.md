# #4 Consultar o saldo de uma conta

- `ver_saldo(numero)` pede `contas:ler` e devolve número, saldo e moeda. Ordem: permissão, formato do número, consulta.
- O saldo fica em `conta.saldo_centavos` (`bigint`) e sai como texto (`"1234.56"`), para quem lê o JSON não o converter para ponto flutuante.
- A consulta filtra por número e pessoa juntos: conta alheia e inexistente seguem o mesmo caminho e dão a mesma resposta.
- Formato do número, que o SPEC não define: dígitos, hífen e um dígito, até 20 caracteres.
- A carga fictícia regrava o saldo a cada início, só em localhost. Se um dia uma ferramenta alterar saldo, isso precisa mudar.
- `ArgumentosMcp` desligou a validação de argumentos da biblioteca para todas as ferramentas: veja [[licoes/2026-12-erros-da-biblioteca-mcp]].
- Nada voltou para o DEV. O QA rodou em `claude`, porque o `agy` devolveu resposta vazia duas vezes.
