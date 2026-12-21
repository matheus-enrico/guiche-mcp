package com.maenrico.app.controller;

import com.maenrico.app.model.PedidoRecusadoException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/** Confere os campos que o agente manda. A recusa diz o campo e o que corrigir, sem repetir o que veio. */
final class CamposMcp {

    private static final Pattern NUMERO = Pattern.compile("[0-9]{1,18}-[0-9]");
    private static final Pattern DATA = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");

    private CamposMcp() {
    }

    static void confereNumero(String numero) {
        if (numero == null || !NUMERO.matcher(numero).matches()) {
            throw invalido("numero", "Informe o número da conta com dígitos, hífen e um dígito, até 20 caracteres. "
                    + "Exemplo: 1001-1.");
        }
    }

    /** Campo não enviado continua nulo. */
    static LocalDate data(String campo, String valor) {
        if (valor == null) {
            return null;
        }
        try {
            if (DATA.matcher(valor).matches()) {
                return LocalDate.parse(valor);
            }
        } catch (DateTimeParseException naoExisteNoCalendario) {
            // Suprimida, e não causa: a biblioteca MCP mostraria a mensagem dela, que repete o que veio.
            PedidoRecusadoException recusa = dataInvalida(campo);
            recusa.addSuppressed(naoExisteNoCalendario);
            throw recusa;
        }
        throw dataInvalida(campo);
    }

    static void confereLimite(Integer limite) {
        if (limite != null && limite < 1) {
            throw invalido("limite", "Informe um número inteiro de 1 a 50, ou deixe o campo de fora para receber até 20.");
        }
    }

    private static PedidoRecusadoException dataInvalida(String campo) {
        return invalido(campo, "Informe uma data que exista, no formato AAAA-MM-DD, ou deixe o campo de fora. "
                + "Exemplo: 2026-01-31.");
    }

    /** A biblioteca MCP responde com a mensagem da exceção e, na linha seguinte, a da causa. */
    private static PedidoRecusadoException invalido(String campo, String correcao) {
        return new PedidoRecusadoException("Campo " + campo + " inválido.", new IllegalArgumentException(correcao));
    }
}
