package com.maenrico.app.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Uma página dos lançamentos de um período, já com os dias que valeram quando a pessoa não os informou. O código de
 * continuação é nulo na última página.
 */
public record Extrato(LocalDate dataInicial, LocalDate dataFinal, List<Lancamento> lancamentos,
        String codigoContinuacao) {

    public boolean haMais() {
        return codigoContinuacao != null;
    }
}
