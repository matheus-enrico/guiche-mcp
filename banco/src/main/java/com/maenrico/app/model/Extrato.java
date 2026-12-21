package com.maenrico.app.model;

import java.time.LocalDate;
import java.util.List;

/** Os lançamentos de um período, já com os dias que valeram quando a pessoa não os informou. */
public record Extrato(LocalDate dataInicial, LocalDate dataFinal, List<Lancamento> lancamentos, boolean haMais) {
}
