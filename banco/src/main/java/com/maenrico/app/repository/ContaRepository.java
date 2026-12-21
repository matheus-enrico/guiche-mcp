package com.maenrico.app.repository;

import com.maenrico.app.model.Conta;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContaRepository extends JpaRepository<Conta, String> {

    List<Conta> findByPessoaIdOrderByNumero(UUID pessoaId);

    Optional<Conta> findByNumeroAndPessoaId(String numero, UUID pessoaId);
}
