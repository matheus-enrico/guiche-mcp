package com.maenrico.app.controller;

import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** A pessoa vem só do sub do token, que é o nome da autenticação. */
final class PessoaAutenticada {

    private PessoaAutenticada() {
    }

    static UUID com(String permissao) {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao.getAuthorities().stream().noneMatch(a -> ("SCOPE_" + permissao).equals(a.getAuthority()))) {
            // A biblioteca MCP responde com a mensagem da exceção e, na linha seguinte, a da causa.
            throw new AccessDeniedException("Acesso recusado.",
                    new AccessDeniedException("O token não tem a permissão " + permissao + "."));
        }
        return UUID.fromString(autenticacao.getName());
    }
}
