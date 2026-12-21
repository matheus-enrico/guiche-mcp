package com.maenrico.app.controller;

import static com.maenrico.app.controller.KeycloakDeTeste.token;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;

/** No servidor de verdade: a página de erro do Tomcat e a do Spring Boot não passam pelo MockMvc. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ExtendWith(OutputCaptureExtension.class)
class ErroForaDasFerramentasTests {

    @LocalServerPort
    int porta;

    @ParameterizedTest
    @CsvSource({"/nao-existe, 404", "/mcp/nao-existe, 404", "/nao;existe, 401"})
    void rotaInexistenteOuEnderecoRecusadoNaoExpoeDetalheTecnico(String rota, int situacao, CapturedOutput log)
            throws Exception {
        String credencial = token("ana", "contas:ler");

        HttpResponse<String> resposta = pede(rota, "Authorization", "Bearer " + credencial);

        assertThat(resposta.statusCode()).isEqualTo(situacao);
        confereSemDetalhe(resposta);
        assertThat(log.getAll()).doesNotContain(credencial);
    }

    @Test
    void rotaInexistenteSemTokenPedeLoginSemDizerSeElaExiste() throws Exception {
        HttpResponse<String> resposta = pede("/nao-existe", "Accept", "text/html");

        assertThat(resposta.statusCode()).isEqualTo(401);
        confereSemDetalhe(resposta);
    }

    private static void confereSemDetalhe(HttpResponse<String> resposta) {
        assertThat(resposta.body()).hasSizeLessThan(500).doesNotContain("trace", "Exception", "java", "org.", "com.",
                "Tomcat", "static resource");
    }

    private HttpResponse<String> pede(String rota, String cabecalho, String valor) throws Exception {
        try (HttpClient http = HttpClient.newHttpClient()) {
            return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + porta + rota))
                    .header(cabecalho, valor).build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}
