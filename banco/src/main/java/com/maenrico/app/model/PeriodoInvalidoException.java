package com.maenrico.app.model;

public class PeriodoInvalidoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public PeriodoInvalidoException() {
        super("A dataInicial não pode ser depois da dataFinal, que é hoje quando não informada. Troque uma das duas.");
    }
}
