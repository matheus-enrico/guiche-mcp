package com.maenrico.app.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.util.UUID;

@Entity
public class Conta {

    @Id
    private String numero;
    private UUID pessoaId;
    private String tipo;
    private long saldoCentavos;

    protected Conta() {
    }

    public String getNumero() {
        return numero;
    }

    public String getTipo() {
        return tipo;
    }

    public long getSaldoCentavos() {
        return saldoCentavos;
    }
}
