package com.maenrico.app.model;

import java.time.LocalDate;

/** De onde a leitura do período segue: os lançamentos que vêm, na ordem do extrato, depois da data e do id daqui. */
public record PosicaoExtrato(LocalDate dataInicial, LocalDate dataFinal, LocalDate data, long id) {

    /** Nenhum lançamento do período vem antes do menor id do dia seguinte ao último. */
    public static PosicaoExtrato inicio(LocalDate dataInicial, LocalDate dataFinal) {
        return new PosicaoExtrato(dataInicial, dataFinal, dataFinal.plusDays(1), Long.MIN_VALUE);
    }

    public PosicaoExtrato depoisDe(Lancamento ultimo) {
        return new PosicaoExtrato(dataInicial, dataFinal, ultimo.getData(), ultimo.getId());
    }

    /** Data nula é a que a pessoa não informou. */
    public boolean mesmoPeriodo(LocalDate inicio, LocalDate fim) {
        return (inicio == null || inicio.equals(dataInicial)) && (fim == null || fim.equals(dataFinal));
    }
}
