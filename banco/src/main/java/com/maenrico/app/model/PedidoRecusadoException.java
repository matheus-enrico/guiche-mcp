package com.maenrico.app.model;

/** Recusa esperada, com texto feito para quem pediu: ele vai na resposta. Qualquer outra exceção é erro interno. */
public class PedidoRecusadoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** A biblioteca MCP responde com o resumo e, na linha seguinte, a mensagem da causa. */
    public PedidoRecusadoException(String resumo, Throwable causa) {
        super(resumo, causa);
    }
}
