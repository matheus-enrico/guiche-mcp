package com.maenrico.app.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.time.LocalDate;

@Entity
public class Lancamento {

    @Id
    private long id;
    private String contaNumero;
    private LocalDate data;
    private String descricao;
    private long valorCentavos;
    private String direcao;

    protected Lancamento() {
    }

    public long getId() {
        return id;
    }

    public LocalDate getData() {
        return data;
    }

    public String getDescricao() {
        return descricao;
    }

    public long getValorCentavos() {
        return valorCentavos;
    }

    public String getDirecao() {
        return direcao;
    }
}
