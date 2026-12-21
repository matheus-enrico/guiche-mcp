package com.maenrico.app.service;

import com.maenrico.app.model.Conta;
import com.maenrico.app.model.ContaNaoEncontradaException;
import com.maenrico.app.repository.ContaRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContaService {

    private final ContaRepository contas;

    ContaService(ContaRepository contas) {
        this.contas = contas;
    }

    @Transactional(readOnly = true)
    public List<Conta> listar(UUID pessoaId) {
        return contas.findByPessoaIdOrderByNumero(pessoaId);
    }

    @Transactional(readOnly = true)
    public Conta consultar(UUID pessoaId, String numero) {
        return contas.findByNumeroAndPessoaId(numero, pessoaId).orElseThrow(ContaNaoEncontradaException::new);
    }
}
