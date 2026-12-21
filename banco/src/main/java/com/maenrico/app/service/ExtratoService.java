package com.maenrico.app.service;

import com.maenrico.app.model.CodigoContinuacaoRecusadoException;
import com.maenrico.app.model.Conta;
import com.maenrico.app.model.ContaNaoEncontradaException;
import com.maenrico.app.model.Extrato;
import com.maenrico.app.model.Lancamento;
import com.maenrico.app.model.PeriodoInvalidoException;
import com.maenrico.app.model.PosicaoExtrato;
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
    private final CodigoContinuacao codigos;
    private final Clock relogio;

    ExtratoService(ContaRepository contas, LancamentoRepository lancamentos, CodigoContinuacao codigos,
            Clock relogio) {
        this.contas = contas;
        this.lancamentos = lancamentos;
        this.codigos = codigos;
        this.relogio = relogio;
    }

    /** Data, limite ou código nulo é o que a pessoa não informou. */
    @Transactional(readOnly = true)
    public Extrato consultar(UUID pessoaId, String numero, LocalDate dataInicial, LocalDate dataFinal,
            Integer limite, String codigo) {
        PosicaoExtrato posicao = codigo == null ? primeira(dataInicial, dataFinal)
                : codigos.le(pessoaId, numero, codigo);
        if (!posicao.mesmoPeriodo(dataInicial, dataFinal)) {
            throw new CodigoContinuacaoRecusadoException();
        }
        Conta conta = contas.findByNumeroAndPessoaId(numero, pessoaId).orElseThrow(ContaNaoEncontradaException::new);
        int quantos = limite == null ? LIMITE_PADRAO : Math.min(limite, LIMITE_MAXIMO);
        // Um além do limite só para saber se há mais.
        List<Lancamento> achados = lancamentos.depoisDe(conta.getNumero(), posicao.dataInicial(), posicao.data(),
                posicao.id(), Limit.of(quantos + 1));
        List<Lancamento> pagina = achados.stream().limit(quantos).toList();
        String proximo = achados.size() > quantos
                ? codigos.gera(pessoaId, numero, posicao.depoisDe(pagina.getLast())) : null;
        return new Extrato(posicao.dataInicial(), posicao.dataFinal(), pagina, proximo);
    }

    private PosicaoExtrato primeira(LocalDate dataInicial, LocalDate dataFinal) {
        LocalDate fim = dataFinal == null ? LocalDate.now(relogio) : dataFinal;
        LocalDate inicio = dataInicial == null ? fim.minusDays(DIAS_PADRAO - 1) : dataInicial;
        if (inicio.isAfter(fim)) {
            throw new PeriodoInvalidoException();
        }
        return PosicaoExtrato.inicio(inicio, fim);
    }
}
