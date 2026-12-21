package com.maenrico.app.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.UncheckedIOException;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.stereotype.Component;
import org.springframework.util.InvalidMimeTypeException;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.ModelAndView;

/**
 * Cabeçalho que não dá para ler, em qualquer rota, é erro de quem pediu. O Spring trata estas exceções como falha
 * interna: responde 500 e registra a mensagem, que repete o cabeçalho.
 */
@Component
class PedidoMalformado implements HandlerExceptionResolver, Ordered {

    @Override
    public ModelAndView resolveException(HttpServletRequest pedido, HttpServletResponse resposta, Object rota,
            Exception erro) {
        if (!(erro instanceof InvalidMediaTypeException || erro instanceof InvalidMimeTypeException)) {
            return null;
        }
        try {
            resposta.sendError(HttpStatus.BAD_REQUEST.value());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new ModelAndView();
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
