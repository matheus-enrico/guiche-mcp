package com.maenrico.app.controller;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

/**
 * Toda resposta de erro que não sai de uma rota passa por aqui, com qualquer Accept: rota inexistente, pedido que o
 * Spring recusou e exceção que escapou. Substitui a página e o JSON do Spring Boot, que mostram o nome do framework e o
 * caminho pedido. Escreve direto na resposta porque o Accept pode ser justamente o que estava errado.
 */
@Controller
class ErroController implements ErrorController {

    /** Todos os métodos, um a um: o erro chega aqui com o método do pedido que falhou, seja qual for. */
    @RequestMapping(path = "/error", method = {RequestMethod.GET, RequestMethod.HEAD, RequestMethod.POST,
        RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.DELETE, RequestMethod.OPTIONS, RequestMethod.TRACE})
    void erro(HttpServletRequest pedido, HttpServletResponse resposta) throws IOException {
        // Sem situação é porque pediram /error direto, que não é rota desta aplicação.
        int situacao = pedido.getAttribute(RequestDispatcher.ERROR_STATUS_CODE) instanceof Integer codigo
                ? codigo : HttpStatus.NOT_FOUND.value();
        resposta.setStatus(situacao);
        resposta.setContentType("application/problem+json");
        resposta.setCharacterEncoding(StandardCharsets.UTF_8);
        resposta.getWriter().write("{\"status\":" + situacao + ",\"title\":\"" + mensagem(situacao) + "\"}");
    }

    private static String mensagem(int situacao) {
        if (situacao == HttpStatus.NOT_FOUND.value()) {
            return "Rota inexistente.";
        }
        if (situacao == HttpStatus.METHOD_NOT_ALLOWED.value()) {
            return "Método não aceito nesta rota.";
        }
        return situacao < HttpStatus.INTERNAL_SERVER_ERROR.value() ? "Pedido inválido."
                : "Erro interno. Tente de novo mais tarde.";
    }
}
