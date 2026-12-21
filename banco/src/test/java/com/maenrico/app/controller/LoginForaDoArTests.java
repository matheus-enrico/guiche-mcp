package com.maenrico.app.controller;

import static com.maenrico.app.controller.KeycloakDeTeste.token;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Nada atende na porta 1: é o servidor de login fora do ar, antes de qualquer ferramenta ser chamada. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.security.oauth2.resourceserver.jwt.issuer-uri=http://localhost:1/realms/fora")
@ExtendWith(OutputCaptureExtension.class)
class LoginForaDoArTests {

    @LocalServerPort
    int porta;

    @Test
    void naoExpoeDetalheERegistraAFalhaSemOToken(CapturedOutput log) throws Exception {
        String credencial = token("ana", "contas:ler");

        HttpResponse<String> resposta;
        try (HttpClient http = HttpClient.newHttpClient()) {
            resposta = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + porta + "/mcp"))
                    .header("Authorization", "Bearer " + credencial).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{}")).build(), HttpResponse.BodyHandlers.ofString());
        }

        // A issue não fixa a situação HTTP: só que a resposta não traga detalhe e o log sirva ao diagnóstico.
        assertThat(resposta.statusCode()).isGreaterThanOrEqualTo(400);
        assertThat(resposta.body()).hasSizeLessThan(500).doesNotContain("trace", "Exception", "java", "org.",
                "localhost:1", "Tomcat");
        assertThat(log.getAll()).contains("localhost:1", "Exception", "\tat ");
        assertThat(log.getAll().contains(credencial)).as("token no log").isFalse();
    }
}
