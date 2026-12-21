package com.maenrico.app.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * O MCP manda o pedido em JSON. O transporte da biblioteca não olha o Content-Type e lê qualquer corpo como JSON:
 * aqui o pedido em outro formato é recusado antes, com o mesmo erro JSON-RPC que ErrosMcp dá ao pedido inválido.
 */
@Component
class CorpoJsonNoMcp extends OncePerRequestFilter {

    @Override
    protected boolean shouldNotFilter(HttpServletRequest pedido) {
        return !(HttpMethod.POST.matches(pedido.getMethod()) && "/mcp".equals(pedido.getRequestURI()));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        if (emJson(pedido.getContentType())) {
            cadeia.doFilter(pedido, resposta);
            return;
        }
        resposta.setStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE.value());
        resposta.setContentType(MediaType.APPLICATION_JSON_VALUE);
        resposta.setCharacterEncoding(StandardCharsets.UTF_8);
        resposta.getWriter().write("{\"jsonrpc\":\"2.0\",\"id\":null,\"error\":{\"code\":-32600,"
                + "\"message\":\"Pedido inválido: envie uma mensagem JSON-RPC 2.0.\"}}");
    }

    private static boolean emJson(String tipo) {
        try {
            return tipo != null && MediaType.APPLICATION_JSON.includes(MediaType.parseMediaType(tipo));
        } catch (InvalidMediaTypeException ilegivel) {
            return false;
        }
    }
}
