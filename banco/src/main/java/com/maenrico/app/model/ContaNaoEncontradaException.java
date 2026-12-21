package com.maenrico.app.model;

/** Vale para conta inexistente e para conta de outra pessoa: quem pede não pode saber qual das duas foi. */
public class ContaNaoEncontradaException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ContaNaoEncontradaException() {
        super("Nenhuma conta da pessoa autenticada tem esse número.");
    }
}
