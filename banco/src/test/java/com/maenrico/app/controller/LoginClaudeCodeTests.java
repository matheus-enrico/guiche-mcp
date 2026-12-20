package com.maenrico.app.controller;

import static com.maenrico.app.controller.ChamadaMcp.com;
import static com.maenrico.app.controller.ChamadaMcp.listarContas;
import static com.maenrico.app.controller.NavegadorDeTeste.CLIENTE;
import static com.maenrico.app.controller.NavegadorDeTeste.RETORNO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** O caminho do Claude Code: do 401 aos metadados, deles ao Keycloak, e de volta com o token. */
@SpringBootTest
@AutoConfigureMockMvc
class LoginClaudeCodeTests {

    private static final String CONTAS_DE_ANA = """
            {"contas":[{"numero":"1001-1","tipo":"corrente"},{"numero":"1002-2","tipo":"poupança"}]}""";

    @Autowired
    MockMvc mvc;

    private final NavegadorDeTeste navegador = new NavegadorDeTeste();

    @Test
    void clienteQueSegueOsMetadadosEntraComPkceEChamaListarContas() throws Exception {
        String desafio = mvc.perform(listarContas()).andExpect(status().isUnauthorized())
                .andReturn().getResponse().getHeader("WWW-Authenticate");
        String metadados = mvc.perform(get(caminho(entreAspas(desafio, "resource_metadata"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String recurso = JsonPath.read(metadados, "$.resource");
        Map<String, Object> keycloak = JsonPath.read(navegador.abre(
                JsonPath.<String>read(metadados, "$.authorization_servers[0]")
                        + "/.well-known/openid-configuration", Map.of()).body(), "$");

        HttpResponse<String> tela = navegador.abre((String) keycloak.get("authorization_endpoint"),
                autorizacao(navegador.desafio(), "S256", RETORNO, recurso));
        Map<String, Object> token = navegador.trocaPorToken((String) keycloak.get("token_endpoint"),
                navegador.entra(tela, "ana"), recurso);

        assertThat(token.get("expires_in")).isEqualTo(300);
        String resposta = mvc.perform(com((String) token.get("access_token"), listarContas()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat((String) JsonPath.read(resposta, "$.result.content[0].text")).isEqualTo(CONTAS_DE_ANA);
    }

    @Test
    void clienteDoClaudeCodeNaoAceitaLoginSoComUsuarioESenha() throws Exception {
        HttpResponse<String> resposta = navegador.envia(emissor() + "/protocol/openid-connect/token", Map.of(
                "grant_type", "password", "client_id", CLIENTE, "username", "ana", "password", "ana",
                "scope", "contas:ler", "resource", KeycloakDeTeste.RECURSO));

        assertThat(resposta.statusCode()).isEqualTo(400);
        assertThat((String) JsonPath.read(resposta.body(), "$.error")).isEqualTo("unauthorized_client");
    }

    @Test
    void clienteDoClaudeCodeExigePkceS256() throws Exception {
        Map<String, String> semPkce = autorizacao(null, null, RETORNO, KeycloakDeTeste.RECURSO);
        Map<String, String> plain = autorizacao(navegador.desafio(), "plain", RETORNO, KeycloakDeTeste.RECURSO);

        for (Map<String, String> pedido : List.of(semPkce, plain)) {
            String destino = navegador.abre(autorizar(), pedido).headers().firstValue("Location").orElse("");
            assertThat(destino).startsWith(RETORNO + "?").contains("error=invalid_request").doesNotContain("code=");
        }
    }

    @Test
    void clienteDoClaudeCodeSoVoltaParaLocalhost8765() throws Exception {
        for (String outro : List.of("http://localhost:8766/callback", "http://localhost:8765/callback/",
                "http://localhost:8765/outro", "https://localhost:8765/callback", "http://127.0.0.1:8765/callback")) {
            HttpResponse<String> resposta = navegador.abre(autorizar(),
                    autorizacao(navegador.desafio(), "S256", outro, KeycloakDeTeste.RECURSO));

            assertThat(resposta.statusCode()).as(outro).isEqualTo(400);
            assertThat(resposta.headers().firstValue("Location")).as(outro).isEmpty();
        }
    }

    @Test
    void clienteDoClaudeCodeEPublicoESemSegredo() throws Exception {
        HttpResponse<String> resposta = navegador.envia(emissor() + "/protocol/openid-connect/token", Map.of(
                "grant_type", "client_credentials", "client_id", CLIENTE));

        assertThat((String) JsonPath.read(resposta.body(), "$.error")).isEqualTo("unauthorized_client");
        assertThat((String) JsonPath.read(resposta.body(), "$.error_description")).contains("Public client");
    }

    private static Map<String, String> autorizacao(String desafio, String metodo, String retorno, String recurso) {
        Map<String, String> pedido = new LinkedHashMap<>();
        pedido.put("client_id", CLIENTE);
        pedido.put("response_type", "code");
        pedido.put("redirect_uri", retorno);
        pedido.put("scope", "contas:ler");
        pedido.put("state", "estado-do-teste");
        pedido.put("resource", recurso);
        if (desafio != null) {
            pedido.put("code_challenge", desafio);
            pedido.put("code_challenge_method", metodo);
        }
        return pedido;
    }

    private static String emissor() {
        return System.getenv("KEYCLOAK_ISSUER");
    }

    private static String autorizar() {
        return emissor() + "/protocol/openid-connect/auth";
    }

    private static String entreAspas(String desafio, String parametro) {
        int inicio = desafio.indexOf(parametro + "=\"") + parametro.length() + 2;
        return desafio.substring(inicio, desafio.indexOf('"', inicio));
    }

    private static String caminho(String endereco) {
        return endereco.substring(System.getenv("URL_BANCO").length());
    }
}
