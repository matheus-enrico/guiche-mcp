# Bibliotecas repetem no log o pedido e o dado lido

- **Erro:** token e número de conta foram parar no log sem nenhuma linha do projeto escrever isso: o Tomcat repete o pedido malformado e o cookie ilegível (só na primeira vez em INFO); Hibernate e Hikari repetem o valor que o PostgreSQL citou no erro; o transporte MCP repete o pedido.
- **Causa:** a mensagem de exceção e os avisos das bibliotecas carregam o que foi lido ou recebido.
- **Como evitar:** registrar só com `FalhaSemDados` (sem mensagem). Biblioteca nova que registre erro: conferir o que ela escreve e, se repetir dado, desligar em `application.properties`. No Tomcat, a regra é uma só, `TomcatSemDadosDoPedido`; não desligue classe por classe.
- **Teste:** provocar a falha de verdade e procurar no log capturado o token e o número de conta, como em `PedidoHttpMalformadoTests` e `ErroInternoTests`.
- Veja [[licoes/2026-12-erros-da-biblioteca-mcp]].
