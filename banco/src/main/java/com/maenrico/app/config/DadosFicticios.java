package com.maenrico.app.config;

import java.time.Clock;
import java.time.LocalDate;
import javax.sql.DataSource;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Só em localhost: carrega Ana e Bia depois das migrações e antes de a porta abrir: quem chega já encontra as contas. */
@Component
class DadosFicticios implements SmartInitializingSingleton {

    private final BancoProperties banco;
    private final DataSource dataSource;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    DadosFicticios(BancoProperties banco, DataSource dataSource, PlatformTransactionManager transacoes, Clock relogio) {
        this.banco = banco;
        this.dataSource = dataSource;
        this.transacao = new TransactionTemplate(transacoes);
        this.relogio = relogio;
    }

    @Override
    public void afterSingletonsInstantiated() {
        if (!banco.local()) {
            return;
        }
        ResourceDatabasePopulator carga = new ResourceDatabasePopulator(new ClassPathResource("dados-ficticios.sql"));
        carga.setSqlScriptEncoding("UTF-8");
        // O dia vai por uma configuração do banco que só vale nesta transação: o script não aceita parâmetro, e o
        // current_date dele usaria outro fuso.
        transacao.executeWithoutResult(estado -> {
            new JdbcTemplate(dataSource).queryForObject("SELECT set_config('banco.hoje', ?, true)", String.class,
                    LocalDate.now(relogio).toString());
            carga.execute(dataSource);
        });
    }
}
