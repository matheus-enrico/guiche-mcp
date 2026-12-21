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
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;

/** No servidor de verdade: a página de erro do Tomcat e a do Spring Boot não passam pelo MockMvc. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ExtendWith(OutputCaptureExtension.class)
class ErroForaDasFerramentasTests {

    private static final String[] ACCEPTS = {"text/html", "application/json", "*/*", "text/event-stream",
        "image/png", "application/json, text/event-stream"};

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

    @ParameterizedTest
    @CsvSource({"GET, /nao-existe", "GET, /", "POST, /nao-existe", "GET, /mcp/extra", "GET, /error",
        "DELETE, /error", "PUT, /nao-existe", "PATCH, /nao-existe", "OPTIONS, /nao-existe", "PUT, /error",
        "PATCH, /error", "OPTIONS, /error"})
    void rotaInexistenteRespondeMensagemSimplesEmQualquerAccept(String metodo, String rota) throws Exception {
        String credencial = token("ana", "contas:ler");

        for (String aceita : ACCEPTS) {
            HttpResponse<String> resposta = pede(metodo, rota, credencial, aceita, "text/plain", "abc");

            assertThat(resposta.statusCode()).as(aceita).isEqualTo(404);
            confereMensagemSimples(resposta);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/list\"}"})
    void multipartSemBoundaryEhErroDoPedido(String corpo) throws Exception {
        String credencial = token("ana", "contas:ler");

        for (String aceita : ACCEPTS) {
            HttpResponse<String> resposta = pede("POST", "/mcp", credencial, aceita, "multipart/form-data", corpo);

            assertThat(resposta.statusCode()).as(aceita).isBetween(400, 499);
            // Sem os dois tipos do MCP no Accept, o transporte recusa com 400 e corpo vazio, como em
            // PedidoMalformadoTests; com eles, o pedido chega ao transporte e recebe o erro JSON-RPC.
            if (aceita.contains("text/event-stream") && aceita.contains("application/json")) {
                confereMensagemSimples(resposta);
            } else {
                confereSemDetalhe(resposta);
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-a-valid-accept", "invalid/header;q=abc", "text/html;q=", "*/*;charset=\"x"})
    void acceptInvalidoEhErroDoPedido(String aceita) throws Exception {
        String credencial = token("ana", "contas:ler");

        for (String rota : new String[] {"/mcp", "/nao-existe"}) {
            HttpResponse<String> resposta = pede("POST", rota, credencial, aceita, "application/json",
                    "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/list\"}");

            assertThat(resposta.statusCode()).as(rota).isEqualTo("/mcp".equals(rota) ? 400 : 404);
            confereMensagemSimples(resposta);
        }
    }

    /** HEAD não tem corpo. TRACE o Tomcat recusa antes da aplicação, sem o token, e a recusa não diz nada. */
    @ParameterizedTest
    @CsvSource({"HEAD, /nao-existe, 404", "HEAD, /error, 404", "TRACE, /nao-existe, 401", "TRACE, /error, 401"})
    void headETraceNaoExpoemDetalhe(String metodo, String rota, int situacao)
            throws Exception {
        String credencial = token("ana", "contas:ler");

        try (HttpClient http = HttpClient.newHttpClient()) {
            HttpResponse<String> resposta = http.send(HttpRequest.newBuilder(
                    URI.create("http://localhost:" + porta + rota)).header("Authorization", "Bearer " + credencial)
                    .header("Accept", "text/html").method(metodo, HttpRequest.BodyPublishers.noBody()).build(),
                    HttpResponse.BodyHandlers.ofString());

            assertThat(resposta.statusCode()).isEqualTo(situacao);
            assertThat(resposta.body()).isEmpty();
        }
    }

    private static void confereMensagemSimples(HttpResponse<String> resposta) {
        confereSemDetalhe(resposta);
        assertThat(resposta.body()).as(resposta.toString()).isNotBlank().doesNotContainIgnoringCase("whitelabel")
                .doesNotContainIgnoringCase("spring").doesNotContainIgnoringCase("<html")
                .doesNotContain("/error", "999", "None", "Internal Server Error", "\"path\"", "timestamp");
    }

    private HttpResponse<String> pede(String metodo, String rota, String credencial, String aceita, String tipo,
            String corpo) throws Exception {
        try (HttpClient http = HttpClient.newHttpClient()) {
            return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + porta + rota))
                    .header("Authorization", "Bearer " + credencial).header("Accept", aceita)
                    .header("Content-Type", tipo)
                    .method(metodo, HttpRequest.BodyPublishers.ofString(corpo)).build(),
                    HttpResponse.BodyHandlers.ofString());
        }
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
