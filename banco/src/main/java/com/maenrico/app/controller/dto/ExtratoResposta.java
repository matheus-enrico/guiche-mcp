package com.maenrico.app.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.maenrico.app.model.Extrato;
import com.maenrico.app.model.Lancamento;
import java.math.BigDecimal;
import java.util.List;

/** O valor vai em texto, como o saldo, e sempre positivo: quem diz se entrou ou saiu é a direção. */
public record ExtratoResposta(String numero, String dataInicial, String dataFinal, String moeda,
        List<LancamentoResposta> lancamentos, boolean haMais,
        @JsonInclude(JsonInclude.Include.NON_NULL) String codigoContinuacao,
        @JsonInclude(JsonInclude.Include.NON_NULL) String aviso) {

    public record LancamentoResposta(String data, String descricao, String valor, String direcao) {

        static LancamentoResposta de(Lancamento lancamento) {
            return new LancamentoResposta(lancamento.getData().toString(), lancamento.getDescricao(),
                    BigDecimal.valueOf(lancamento.getValorCentavos(), 2).toPlainString(), lancamento.getDirecao());
        }
    }

    public static ExtratoResposta de(String numero, Extrato extrato) {
        return new ExtratoResposta(numero, extrato.dataInicial().toString(), extrato.dataFinal().toString(), "BRL",
                extrato.lancamentos().stream().map(LancamentoResposta::de).toList(), extrato.haMais(),
                extrato.codigoContinuacao(), aviso(extrato));
    }

    private static String aviso(Extrato extrato) {
        if (extrato.haMais()) {
            return "Há mais lançamentos neste período. Para ver os próximos, repita o pedido com o mesmo numero e este "
                    + "codigoContinuacao.";
        }
        return extrato.lancamentos().isEmpty() ? "Não houve lançamentos neste período." : null;
    }
}
