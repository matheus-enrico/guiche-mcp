package com.maenrico.app.service;

import com.maenrico.app.model.Conta;
import com.maenrico.app.model.ContaNaoEncontradaException;
import com.maenrico.app.model.Extrato;
import com.maenrico.app.model.Lancamento;
import com.maenrico.app.model.PeriodoInvalidoException;
import com.maenrico.app.repository.ContaRepository;
import com.maenrico.app.repository.LancamentoRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExtratoService {

    private static final int DIAS_PADRAO = 30;
    private static final int LIMITE_PADRAO = 20;
    private static final int LIMITE_MAXIMO = 50;

    private final ContaRepository contas;
    private final LancamentoRepository lancamentos;
    private final Clock relogio;

    ExtratoService(ContaRepository contas, LancamentoRepository lancamentos, Clock relogio) {
        this.contas = contas;
        this.lancamentos = lancamentos;
        this.relogio = relogio;
    }

    /** Data ou limite nulo é o que a pessoa não informou. */
    @Transactional(readOnly = true)
    public Extrato consultar(UUID pessoaId, String numero, LocalDate dataInicial, LocalDate dataFinal,
            Integer limite) {
        LocalDate fim = dataFinal == null ? LocalDate.now(relogio) : dataFinal;
        LocalDate inicio = dataInicial == null ? fim.minusDays(DIAS_PADRAO - 1) : dataInicial;
        if (inicio.isAfter(fim)) {
            throw new PeriodoInvalidoException();
        }
        Conta conta = contas.findByNumeroAndPessoaId(numero, pessoaId).orElseThrow(ContaNaoEncontradaException::new);
        int quantos = limite == null ? LIMITE_PADRAO : Math.min(limite, LIMITE_MAXIMO);
        // Um além do limite só para saber se há mais.
        List<Lancamento> achados = lancamentos.findByContaNumeroAndDataBetweenOrderByDataDescIdDesc(
                conta.getNumero(), inicio, fim, Limit.of(quantos + 1));
        return new Extrato(inicio, fim, achados.stream().limit(quantos).toList(), achados.size() > quantos);
    }
}
