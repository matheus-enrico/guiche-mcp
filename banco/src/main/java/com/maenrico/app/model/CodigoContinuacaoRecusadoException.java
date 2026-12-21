package com.maenrico.app.model;

/** Um texto só para todos os motivos: dizer qual foi contaria a quem pede algo sobre uma conta que não é dele. */
public class CodigoContinuacaoRecusadoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public CodigoContinuacaoRecusadoException() {
        super("Envie o codigoContinuacao exatamente como veio na última resposta, com o mesmo numero e sem datas. Se "
                + "não der certo, recomece a consulta sem o código.");
    }
}
