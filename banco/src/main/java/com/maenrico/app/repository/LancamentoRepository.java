package com.maenrico.app.repository;

import com.maenrico.app.model.Lancamento;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface LancamentoRepository extends JpaRepository<Lancamento, Long> {

    /** Os lançamentos desde a data inicial, inclusive, que vêm depois da posição (data e id) na ordem do extrato. */
    @Query("""
            select l from Lancamento l
            where l.contaNumero = :contaNumero and l.data >= :dataInicial and (l.data, l.id) < (:data, :id)
            order by l.data desc, l.id desc""")
    List<Lancamento> depoisDe(String contaNumero, LocalDate dataInicial, LocalDate data, long id, Limit limite);
}
