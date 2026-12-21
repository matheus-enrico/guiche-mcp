package com.maenrico.app.config;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;

/**
 * O Tomcat registra o que não consegue ler no pedido (linha, cabeçalho, cookie, parâmetro) repetindo-o, e com isso
 * token ou número de conta. Todos esses registros passam pelo UserDataHelper, que só olha esta propriedade de sistema,
 * e uma vez por classe, ao carregá-la. Por isso ela é definida aqui, antes de o servidor subir, ao iniciar a aplicação
 * ou um teste, e sobrepõe a que vier de fora. Quem mandou o pedido continua recebendo 400.
 */
class TomcatSemDadosDoPedido implements EnvironmentPostProcessor {

    private static final String PROPRIEDADE = "org.apache.juli.logging.UserDataHelper.CONFIG";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment ambiente, SpringApplication aplicacao) {
        System.setProperty(PROPRIEDADE, "NONE");
    }
}
