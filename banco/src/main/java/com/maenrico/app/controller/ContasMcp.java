package com.maenrico.app.controller;

import com.maenrico.app.controller.dto.ContasResposta;
import com.maenrico.app.controller.dto.ContasResposta.ContaResposta;
import com.maenrico.app.controller.dto.SaldoResposta;
import com.maenrico.app.model.Conta;
import com.maenrico.app.model.ContaNaoEncontradaException;
import com.maenrico.app.model.PedidoRecusadoException;
import com.maenrico.app.service.ContaService;
import java.util.UUID;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

@Component
class ContasMcp {

    private final ContaService contas;

    ContasMcp(ContaService contas) {
        this.contas = contas;
    }

    @McpTool(name = "listar_contas", description = "Lista o número e o tipo das contas da pessoa autenticada.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    ContasResposta listarContas() {
        return new ContasResposta(contas.listar(PessoaAutenticada.com("contas:ler")).stream()
                .map(conta -> new ContaResposta(conta.getNumero(), conta.getTipo())).toList());
    }

    @McpTool(name = "ver_saldo", description = "Mostra o saldo de uma conta da pessoa autenticada, em reais (BRL), com "
            + "ponto antes dos centavos. Os números das contas dela estão em listar_contas.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    SaldoResposta verSaldo(@McpToolParam(description = "Número da conta como aparece em listar_contas: dígitos, hífen "
            + "e um dígito, até 20 caracteres. Exemplo: 1001-1.") String numero) {
        UUID pessoa = PessoaAutenticada.com("contas:ler");
        CamposMcp.confereNumero(numero);
        try {
            Conta conta = contas.consultar(pessoa, numero);
            return SaldoResposta.emReais(conta.getNumero(), conta.getSaldoCentavos());
        } catch (ContaNaoEncontradaException e) {
            throw new PedidoRecusadoException("Conta não encontrada.", e);
        }
    }
}
