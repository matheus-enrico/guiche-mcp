package com.maenrico.app.config;

import java.sql.SQLException;
import org.springframework.transaction.TransactionSystemException;

/**
 * Cópia de uma exceção para o log: classe, SQLState, pilha e causas. A mensagem fica de fora porque o banco e as
 * bibliotecas repetem nela os valores que leram ou receberam.
 */
final class FalhaSemDados extends Exception {

    private static final long serialVersionUID = 1L;

    private FalhaSemDados(Throwable original) {
        super(descricao(original), original.getCause() == null ? null : new FalhaSemDados(original.getCause()));
        setStackTrace(original.getStackTrace());
        // Se desfazer a transação também falha, o erro que começou tudo só aparece aqui.
        if (original instanceof TransactionSystemException transacao && transacao.getApplicationException() != null) {
            addSuppressed(new FalhaSemDados(transacao.getApplicationException()));
        }
    }

    static FalhaSemDados de(Throwable original) {
        return new FalhaSemDados(original);
    }

    private static String descricao(Throwable original) {
        String classe = original.getClass().getName();
        return original instanceof SQLException sql ? classe + " (SQLState " + sql.getSQLState() + ")" : classe;
    }
}
