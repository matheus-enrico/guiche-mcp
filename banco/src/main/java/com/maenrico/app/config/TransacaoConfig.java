package com.maenrico.app.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.transaction.autoconfigure.TransactionManagerCustomizers;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.DefaultTransactionStatus;

@Configuration
class TransacaoConfig {

    /** O mesmo do Spring Boot, que só cria o dele se não houver outro. */
    @Bean
    PlatformTransactionManager transactionManager(ObjectProvider<TransactionManagerCustomizers> ajustes) {
        JpaTransactionManager transacoes = new GuardaOErroOriginal();
        ajustes.ifAvailable(ajuste -> ajuste.customize(transacoes));
        return transacoes;
    }

    /**
     * Quando a conexão cai, desfazer a transação também falha, e esse segundo erro toma o lugar do que começou tudo. O
     * Spring só guarda o original dentro de uma TransactionSystemException: é de lá que FalhaSemDados o tira.
     */
    private static final class GuardaOErroOriginal extends JpaTransactionManager {

        private static final long serialVersionUID = 1L;

        @Override
        protected void doRollback(DefaultTransactionStatus situacao) {
            try {
                super.doRollback(situacao);
            } catch (RuntimeException e) {
                throw new TransactionSystemException("Não foi possível desfazer a transação.", e);
            }
        }
    }
}
