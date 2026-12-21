package com.maenrico.app.controller.dto;

import java.math.BigDecimal;

/** O saldo vai em texto: como número em JSON, quem lê poderia convertê-lo para ponto flutuante. */
public record SaldoResposta(String numero, String saldo, String moeda) {

    public static SaldoResposta emReais(String numero, long centavos) {
        return new SaldoResposta(numero, BigDecimal.valueOf(centavos, 2).toPlainString(), "BRL");
    }
}
