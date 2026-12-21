package com.maenrico.app.controller;

import com.maenrico.app.controller.dto.ExtratoResposta;
import com.maenrico.app.model.CodigoContinuacaoRecusadoException;
import com.maenrico.app.model.ContaNaoEncontradaException;
import com.maenrico.app.model.PedidoRecusadoException;
import com.maenrico.app.model.PeriodoInvalidoException;
import com.maenrico.app.service.ExtratoService;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

@Component
class ExtratoMcp {

    private final ExtratoService extratos;

    ExtratoMcp(ExtratoService extratos) {
        this.extratos = extratos;
    }

    @McpTool(name = "ver_extrato", description = "Mostra os lançamentos de uma conta da pessoa autenticada em um "
            + "período, do mais recente ao mais antigo, com data, descrição, valor em reais (BRL, com ponto antes dos "
            + "centavos) e direção (entrada ou saída). As datas usam o formato AAAA-MM-DD, e os dias inicial e final "
            + "entram inteiros. Sem datas, consulta os últimos 30 dias, contando hoje. Traz até 20 lançamentos, ou "
            + "quantos o limite pedir, no máximo 50. haMais verdadeiro significa que o período tem mais lançamentos: "
            + "para ver os próximos, repita o pedido com o mesmo numero e o codigoContinuacao da resposta, até haMais "
            + "vir falso. Os números das contas estão em listar_contas.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    ExtratoResposta verExtrato(
            @McpToolParam(description = "Número da conta como aparece em listar_contas. Exemplo: 1001-1.")
            String numero,
            @McpToolParam(required = false, description = "Primeiro dia do período, no formato AAAA-MM-DD. Sem ela, o "
                    + "período tem os 30 dias que terminam na dataFinal.")
            String dataInicial,
            @McpToolParam(required = false, description = "Último dia do período, no formato AAAA-MM-DD. Sem ela, vai "
                    + "até hoje.")
            String dataFinal,
            @McpToolParam(required = false, description = "Quantos lançamentos trazer, de 1 a 50. Sem ele, até 20. "
                    + "Acima de 50, vêm no máximo 50.")
            Integer limite,
            @McpToolParam(required = false, description = "Para continuar um extrato: o codigoContinuacao da resposta "
                    + "anterior, sem mudar nada. Ele já guarda o período, então deixe as datas de fora. Só vale para "
                    + "a mesma conta.")
            String codigoContinuacao) {
        UUID pessoa = PessoaAutenticada.com("extrato:ler");
        CamposMcp.confereNumero(numero);
        LocalDate inicio = CamposMcp.data("dataInicial", dataInicial);
        LocalDate fim = CamposMcp.data("dataFinal", dataFinal);
        CamposMcp.confereLimite(limite);
        try {
            return ExtratoResposta.de(numero, extratos.consultar(pessoa, numero, inicio, fim, limite,
                    codigoContinuacao));
        } catch (CodigoContinuacaoRecusadoException e) {
            throw new PedidoRecusadoException("Código de continuação recusado.", e);
        } catch (PeriodoInvalidoException e) {
            throw new PedidoRecusadoException("Período inválido.", e);
        } catch (ContaNaoEncontradaException e) {
            throw new PedidoRecusadoException("Conta não encontrada.", e);
        }
    }
}
