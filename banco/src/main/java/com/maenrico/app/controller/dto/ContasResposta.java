package com.maenrico.app.controller.dto;

import java.util.List;

public record ContasResposta(List<ContaResposta> contas) {

    public record ContaResposta(String numero, String tipo) {
    }
}
