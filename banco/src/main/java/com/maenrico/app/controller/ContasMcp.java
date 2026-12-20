package com.maenrico.app.controller;

import com.maenrico.app.controller.dto.ContasResposta;
import com.maenrico.app.controller.dto.ContasResposta.ContaResposta;
import com.maenrico.app.service.ContaService;
import java.util.UUID;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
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
        return new ContasResposta(contas.listar(pessoaCom("contas:ler")).stream()
                .map(conta -> new ContaResposta(conta.getNumero(), conta.getTipo())).toList());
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
