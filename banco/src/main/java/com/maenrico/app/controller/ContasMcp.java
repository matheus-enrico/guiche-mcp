package com.maenrico.app.controller;

import com.maenrico.app.controller.dto.ContasResposta;
import com.maenrico.app.controller.dto.ContasResposta.ContaResposta;
import com.maenrico.app.controller.dto.SaldoResposta;
import com.maenrico.app.model.Conta;
import com.maenrico.app.model.ContaNaoEncontradaException;
import com.maenrico.app.service.ContaService;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
class ContasMcp {

    private static final Pattern NUMERO = Pattern.compile("[0-9]{1,18}-[0-9]");

    private final ContaService contas;

    ContasMcp(ContaService contas) {
        this.contas = contas;
    }

    @McpTool(name = "listar_contas", description = "Lista o número e o tipo das contas da pessoa autenticada.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    ContasResposta listarContas() {
        return new ContasResposta(contas.listar(pessoaCom("contas:ler")).stream()
                .map(conta -> new ContaResposta(conta.getNumero(), conta.getTipo())).toList());
    }

    @McpTool(name = "ver_saldo", description = "Mostra o saldo de uma conta da pessoa autenticada, em reais (BRL), com "
            + "ponto antes dos centavos. Os números das contas dela estão em listar_contas.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    SaldoResposta verSaldo(@McpToolParam(description = "Número da conta como aparece em listar_contas: dígitos, hífen "
            + "e um dígito, até 20 caracteres. Exemplo: 1001-1.") String numero) {
        UUID pessoa = pessoaCom("contas:ler");
        if (numero == null || !NUMERO.matcher(numero).matches()) {
            throw new IllegalArgumentException("Campo numero inválido.", new IllegalArgumentException(
                    "Informe o número da conta com dígitos, hífen e um dígito, até 20 caracteres. Exemplo: 1001-1."));
        }
        try {
            Conta conta = contas.consultar(pessoa, numero);
            return SaldoResposta.emReais(conta.getNumero(), conta.getSaldoCentavos());
        } catch (ContaNaoEncontradaException e) {
            throw new IllegalArgumentException("Conta não encontrada.", e);
        }
    }

    /** A pessoa vem só do sub do token, que é o nome da autenticação. */
    private static UUID pessoaCom(String permissao) {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao.getAuthorities().stream().noneMatch(a -> ("SCOPE_" + permissao).equals(a.getAuthority()))) {
            // A biblioteca MCP responde com a mensagem da exceção e, na linha seguinte, a da causa.
            throw new AccessDeniedException("Acesso recusado.",
                    new AccessDeniedException("O token não tem a permissão " + permissao + "."));
        }
        return UUID.fromString(autenticacao.getName());
    }
}
