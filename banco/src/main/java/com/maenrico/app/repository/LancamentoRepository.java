package com.maenrico.app.repository;

import com.maenrico.app.model.Lancamento;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LancamentoRepository extends JpaRepository<Lancamento, Long> {

    /** Between inclui os dois dias. */
    List<Lancamento> findByContaNumeroAndDataBetweenOrderByDataDescIdDesc(String contaNumero, LocalDate dataInicial,
            LocalDate dataFinal, Limit limite);
}
