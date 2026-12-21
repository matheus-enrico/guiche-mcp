package com.maenrico.app.controller;

import static com.maenrico.app.controller.KeycloakDeTeste.token;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * As recusas vistas de fora, no servidor de verdade: o MockMvc não passa pela página de erro, que pode trocar a
 * situação, os cabeçalhos ou o corpo.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class RecusaNoServidorTests {

    private static final String LISTAR_CONTAS = """
            {"jsonrpc": "2.0", "id": 1, "method": "tools/call", "params": {"name": "listar_contas", "arguments": {}}}""";
    private static final String MCP_ACCEPT = "application/json, text/event-stream";

    @LocalServerPort
    int porta;

    @ParameterizedTest
    @CsvSource({"POST, /mcp, application/json", "POST, /mcp, text/plain", "GET, /mcp, text/html",
        "GET, /nao-existe, text/html", "GET, /error, application/json", "DELETE, /nao-existe, */*"})
    void semTokenRecebe401ComOEnderecoDosMetadadosQueLevaAoLogin(String metodo, String rota, String tipo)
            throws Exception {
        HttpResponse<String> resposta = pede(metodo, rota, null, MCP_ACCEPT, tipo, LISTAR_CONTAS);

        assertThat(resposta.statusCode()).isEqualTo(401);
        String desafio = resposta.headers().firstValue("WWW-Authenticate").orElse("");
        Matcher endereco = Pattern.compile("resource_metadata=\"([^\"]+)\"").matcher(desafio);
        assertThat(endereco.find()).as(desafio).isTrue();
        assertThat(desafio).startsWith("Bearer");
        assertThat(resposta.body()).doesNotContain("Exception", "java", "org.", "Tomcat", "spring");

        HttpResponse<String> metadados = pede("GET", URI.create(endereco.group(1)).getPath(), null,
                "application/json", "application/json", "");
        assertThat(metadados.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(metadados.body(), "$.resource")).isEqualTo(KeycloakDeTeste.RECURSO);
    }

    @Test
    void semPermissaoContinuaComoErroDaFerramentaENaoComoErroInterno() throws Exception {
        HttpResponse<String> resposta = pede("POST", "/mcp", token("ana", "extrato:ler"), MCP_ACCEPT,
                "application/json", LISTAR_CONTAS);

        assertThat(resposta.statusCode()).isEqualTo(200);
        assertThat((Boolean) JsonPath.read(resposta.body(), "$.result.isError")).isTrue();
        assertThat(resposta.body()).contains("contas:ler").doesNotContain("Erro interno", "1001-1", "1002-2");
    }

    @ParameterizedTest
    @ValueSource(strings = {"application/json", "application/json; charset=utf-8", "APPLICATION/JSON"})
    void corpoEmJsonChegaAFerramenta(String tipo) throws Exception {
        HttpResponse<String> resposta = pede("POST", "/mcp", token("ana", "contas:ler"), MCP_ACCEPT, tipo,
                LISTAR_CONTAS);

        assertThat(resposta.statusCode()).isEqualTo(200);
        assertThat(resposta.body()).contains("1001-1");
    }

    @ParameterizedTest
    @ValueSource(strings = {"text/plain", "application/x-www-form-urlencoded", "application/xml", "application/",
        "application/json;charset=\"x", "json", "*/*", "application/*"})
    void corpoForaDeJsonOuTipoIlegivelEhRecusadoCom415(String tipo) throws Exception {
        HttpResponse<String> resposta = pede("POST", "/mcp", token("ana", "contas:ler"), MCP_ACCEPT, tipo,
                LISTAR_CONTAS);

        assertThat(resposta.statusCode()).as(tipo).isEqualTo(415);
        assertThat((Integer) JsonPath.read(resposta.body(), "$.error.code")).isEqualTo(-32600);
        // Texto fixo: não repete o Content-Type que veio.
        assertThat((String) JsonPath.read(resposta.body(), "$.error.message"))
                .isEqualTo("Pedido inválido: envie uma mensagem JSON-RPC 2.0.");
        assertThat(resposta.body()).doesNotContain("1001-1");
    }

    @Test
    void corpoSemContentTypeEhRecusadoCom415() throws Exception {
        HttpRequest pedido = HttpRequest.newBuilder(URI.create("http://localhost:" + porta + "/mcp"))
                .header("Authorization", "Bearer " + token("ana", "contas:ler")).header("Accept", MCP_ACCEPT)
                .POST(HttpRequest.BodyPublishers.ofString(LISTAR_CONTAS)).build();
        HttpResponse<String> resposta;
        try (HttpClient http = HttpClient.newHttpClient()) {
            resposta = http.send(pedido, HttpResponse.BodyHandlers.ofString());
        }

        assertThat(resposta.statusCode()).isEqualTo(415);
        assertThat(resposta.body()).doesNotContain("1001-1");
    }

    @ParameterizedTest
    @CsvSource({"OPTIONS, /nao-existe", "PUT, /mcp", "PATCH, /nao-existe", "OPTIONS, /error", "PROPFIND, /nao-existe",
        "PROPFIND, /error", "FOO, /mcp", "MKCOL, /"})
    void outrosMetodosNaoExpoemDetalhe(String metodo, String rota) throws Exception {
        HttpResponse<String> resposta = pede(metodo, rota, token("ana", "contas:ler"), "*/*", "application/json",
                "{}");

        assertThat(resposta.statusCode()).as(metodo + " " + rota).isBetween(200, 499);
        assertThat(resposta.body()).hasSizeLessThan(500).doesNotContain("Exception", "java", "org.", "Tomcat")
                .doesNotContainIgnoringCase("spring").doesNotContainIgnoringCase("whitelabel")
                .doesNotContain("timestamp", "\"path\"");
    }

    private HttpResponse<String> pede(String metodo, String rota, String credencial, String aceita, String tipo,
            String corpo) throws Exception {
        HttpRequest.Builder pedido = HttpRequest.newBuilder(URI.create("http://localhost:" + porta + rota))
                .header("Accept", aceita).header("Content-Type", tipo)
                .method(metodo, HttpRequest.BodyPublishers.ofString(corpo));
        if (credencial != null) {
            pedido.header("Authorization", "Bearer " + credencial);
        }
        try (HttpClient http = HttpClient.newHttpClient()) {
            return http.send(pedido.build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}
