package com.maenrico.app.config;

import javax.sql.DataSource;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

/** Só em localhost: carrega Ana e Bia depois das migrações e antes de a porta abrir: quem chega já encontra as contas. */
@Component
class DadosFicticios implements SmartInitializingSingleton {

    private final BancoProperties banco;
    private final DataSource dataSource;

    DadosFicticios(BancoProperties banco, DataSource dataSource) {
        this.banco = banco;
        this.dataSource = dataSource;
    }

    @Override
    public void afterSingletonsInstantiated() {
        if (!banco.local()) {
            return;
        }
        ResourceDatabasePopulator carga = new ResourceDatabasePopulator(new ClassPathResource("dados-ficticios.sql"));
        carga.setSqlScriptEncoding("UTF-8");
        carga.execute(dataSource);
    }
}
