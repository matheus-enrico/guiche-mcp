package com.maenrico.app.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Os pedidos que um cliente MCP manda a {@code POST /mcp}. */
final class ChamadaMcp {

    private ChamadaMcp() {
    }

    static MockHttpServletRequestBuilder listarContas() {
        return listarContas("{}");
    }

    static MockHttpServletRequestBuilder listarContas(String argumentos) {
        return mcp("""
                {"jsonrpc": "2.0", "id": 1, "method": "tools/call",
                 "params": {"name": "listar_contas", "arguments": %s}}""".formatted(argumentos));
    }

    static MockHttpServletRequestBuilder listarContasSemArgumentos() {
        return mcp("""
                {"jsonrpc": "2.0", "id": 1, "method": "tools/call", "params": {"name": "listar_contas"}}""");
    }

    static MockHttpServletRequestBuilder verSaldo(String argumentos) {
        return mcp("""
                {"jsonrpc": "2.0", "id": 1, "method": "tools/call",
                 "params": {"name": "ver_saldo", "arguments": %s}}""".formatted(argumentos));
    }

    static MockHttpServletRequestBuilder verExtrato(String argumentos) {
        return mcp("""
                {"jsonrpc": "2.0", "id": 1, "method": "tools/call",
                 "params": {"name": "ver_extrato", "arguments": %s}}""".formatted(argumentos));
    }

    static MockHttpServletRequestBuilder listarFerramentas() {
        return mcp("""
                {"jsonrpc": "2.0", "id": 1, "method": "tools/list"}""");
    }

    static MockHttpServletRequestBuilder mcp(String corpo) {
        return post("/mcp").contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
                .content(corpo);
    }

    static MockHttpServletRequestBuilder com(String token, MockHttpServletRequestBuilder pedido) {
        return pedido.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }
}
