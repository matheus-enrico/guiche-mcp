package com.maenrico.app.controller;

import static com.maenrico.app.controller.ChamadaMcp.com;
import static com.maenrico.app.controller.ChamadaMcp.listarContas;
import static com.maenrico.app.controller.NavegadorDeTeste.CLIENTE;
import static com.maenrico.app.controller.NavegadorDeTeste.RETORNO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jwt.SignedJWT;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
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
    private static final String CONTAS_DE_BIA = """
            {"contas":[{"numero":"2001-1","tipo":"corrente"}]}""";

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
        List<String> escopos = JsonPath.read(metadados, "$.scopes_supported");
        Map<String, Object> keycloak = JsonPath.read(navegador.abre(
                JsonPath.<String>read(metadados, "$.authorization_servers[0]")
                        + "/.well-known/openid-configuration", Map.of()).body(), "$");

        HttpResponse<String> tela = navegador.abre((String) keycloak.get("authorization_endpoint"),
                autorizacao(navegador.desafio(), "S256", RETORNO, recurso, String.join(" ", escopos)));
        String destino = navegador.entraERecebeDestino(tela, "ana");
        assertThat(destino).contains("state=estado-do-teste");
        Map<String, Object> token = navegador.trocaPorToken((String) keycloak.get("token_endpoint"),
                NavegadorDeTeste.extraiCodigo(destino), recurso);

        assertThat(token.get("expires_in")).isEqualTo(300);
        String accessToken = (String) token.get("access_token");
        var claims = SignedJWT.parse(accessToken).getJWTClaimsSet();
        assertThat(Duration.between(claims.getIssueTime().toInstant(), claims.getExpirationTime().toInstant()))
                .isEqualTo(Duration.ofMinutes(5));
        assertThat(claims.getIssuer()).isEqualTo(emissor());
        assertThat(claims.getAudience()).containsExactly(recurso);
        assertThat(claims.getStringClaim("scope").split(" ")).contains("contas:ler", "extrato:ler");

        String resposta = mvc.perform(com(accessToken, listarContas()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat((String) JsonPath.read(resposta, "$.result.content[0].text")).isEqualTo(CONTAS_DE_ANA);
    }

    @Test
    void biaPeloMesmoFluxoVeSoAsPropriasContas() throws Exception {
        NavegadorDeTeste navegadorDeBia = new NavegadorDeTeste();
        HttpResponse<String> tela = navegadorDeBia.abre(autorizar(),
                autorizacao(navegadorDeBia.desafio(), "S256", RETORNO, KeycloakDeTeste.RECURSO, "contas:ler"));
        Map<String, Object> token = navegadorDeBia.trocaPorToken(endpointDeToken(),
                navegadorDeBia.entra(tela, "bia"), KeycloakDeTeste.RECURSO);

        String resposta = mvc.perform(com((String) token.get("access_token"), listarContas()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat((String) JsonPath.read(resposta, "$.result.content[0].text")).isEqualTo(CONTAS_DE_BIA);
        assertThat(resposta).doesNotContain("1001-1", "1002-2");
    }

    @Test
    void tokenDoClaudeCodeSemRecursoERecusadoPeloServidor() throws Exception {
        HttpResponse<String> tela = navegador.abre(autorizar(),
                autorizacao(navegador.desafio(), "S256", RETORNO, null, "contas:ler"));
        Map<String, Object> token = navegador.trocaPorToken(endpointDeToken(), navegador.entra(tela, "ana"), null);

        mvc.perform(com((String) token.get("access_token"), listarContas()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void keycloakRecusaRecursoDeOutroEnderecoOuComBarraExtra() throws Exception {
        for (String recursoErrado : List.of("https://outro.exemplo.test/mcp", KeycloakDeTeste.RECURSO + "/")) {
            NavegadorDeTeste sessao = new NavegadorDeTeste();
            HttpResponse<String> tela = sessao.abre(autorizar(),
                    autorizacao(sessao.desafio(), "S256", RETORNO, recursoErrado, "contas:ler"));
            HttpResponse<String> resposta = sessao.trocaPorTokenBruto(endpointDeToken(),
                    sessao.entra(tela, "ana"), recursoErrado);

            assertThat(resposta.statusCode()).as(recursoErrado).isEqualTo(400);
            Map<String, Object> erro = JsonPath.read(resposta.body(), "$");
            assertThat(erro).as(recursoErrado).containsEntry("error", "invalid_target")
                    .doesNotContainKey("access_token");
        }
    }

    @Test
    void tokenDoClaudeCodeSoComExtratoLerNaoListaContas() throws Exception {
        HttpResponse<String> tela = navegador.abre(autorizar(),
                autorizacao(navegador.desafio(), "S256", RETORNO, KeycloakDeTeste.RECURSO, "extrato:ler"));
        Map<String, Object> token = navegador.trocaPorToken(endpointDeToken(),
                navegador.entra(tela, "ana"), KeycloakDeTeste.RECURSO);

        String resposta = mvc.perform(com((String) token.get("access_token"), listarContas()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat((Boolean) JsonPath.read(resposta, "$.result.isError")).isTrue();
        assertThat(resposta).doesNotContain("1001-1", "1002-2");
    }

    @Test
    void trocaDeCodigoFalhaComVerificadorErradoAusenteRetornoDiferenteOuCodigoRepetido() throws Exception {
        HttpResponse<String> tela = navegador.abre(autorizar(),
                autorizacao(navegador.desafio(), "S256", RETORNO, KeycloakDeTeste.RECURSO, "contas:ler"));
        String codigo = navegador.entra(tela, "ana");

        HttpResponse<String> semVerificador = navegador.troca(endpointDeToken(), codigo,
                KeycloakDeTeste.RECURSO, RETORNO, null);
        assertThat(semVerificador.statusCode()).isEqualTo(400);
        assertThat((String) JsonPath.read(semVerificador.body(), "$.error")).isEqualTo("invalid_grant");

        HttpResponse<String> verificadorErrado = navegador.troca(endpointDeToken(), codigo,
                KeycloakDeTeste.RECURSO, RETORNO, "verificador-que-nao-bate-com-o-desafio-pkce-12345");
        assertThat(verificadorErrado.statusCode()).isEqualTo(400);
        assertThat((String) JsonPath.read(verificadorErrado.body(), "$.error")).isEqualTo("invalid_grant");

        HttpResponse<String> retornoErrado = navegador.troca(endpointDeToken(), codigo,
                KeycloakDeTeste.RECURSO, "http://localhost:8766/callback", "outro");
        assertThat(retornoErrado.statusCode()).isEqualTo(400);

        // Código consumido ou invalidado após falha não pode mais gerar token
        Map<String, Object> reutilizado = navegador.trocaPorToken(endpointDeToken(), codigo, KeycloakDeTeste.RECURSO);
        assertThat(reutilizado).containsEntry("error", "invalid_grant").doesNotContainKey("access_token");
    }

    @Test
    void codigoJaUsadoNaoPodeSerTrocadoDuasVezes() throws Exception {
        HttpResponse<String> tela = navegador.abre(autorizar(),
                autorizacao(navegador.desafio(), "S256", RETORNO, KeycloakDeTeste.RECURSO, "contas:ler"));
        String codigo = navegador.entra(tela, "ana");

        Map<String, Object> primeira = navegador.trocaPorToken(endpointDeToken(), codigo, KeycloakDeTeste.RECURSO);
        assertThat(primeira).containsKey("access_token");

        Map<String, Object> segunda = navegador.trocaPorToken(endpointDeToken(), codigo, KeycloakDeTeste.RECURSO);
        assertThat(segunda).containsEntry("error", "invalid_grant").doesNotContainKey("access_token");
    }

    @Test
    void clienteDoClaudeCodeNaoAceitaLoginSoComUsuarioESenha() throws Exception {
        HttpResponse<String> resposta = navegador.envia(endpointDeToken(), Map.of(
                "grant_type", "password", "client_id", CLIENTE, "username", "ana", "password", "ana",
                "scope", "contas:ler", "resource", KeycloakDeTeste.RECURSO));

        assertThat(resposta.statusCode()).isEqualTo(400);
        assertThat((String) JsonPath.read(resposta.body(), "$.error")).isEqualTo("unauthorized_client");
    }

    @Test
    void clienteDoClaudeCodeNaoAceitaFluxoImplicito() throws Exception {
        Map<String, String> implicito = autorizacao(navegador.desafio(), "S256", RETORNO,
                KeycloakDeTeste.RECURSO, "contas:ler");
        implicito.put("response_type", "token");

        String destino = navegador.abre(autorizar(), implicito).headers().firstValue("Location").orElse("");
        assertThat(destino).startsWith(RETORNO).contains("error=unauthorized_client").doesNotContain("access_token=");
    }

    @Test
    void clienteDoClaudeCodeExigePkceS256() throws Exception {
        Map<String, String> semPkce = autorizacao(null, null, RETORNO, KeycloakDeTeste.RECURSO, "contas:ler");
        Map<String, String> plain = autorizacao(navegador.desafio(), "plain", RETORNO,
                KeycloakDeTeste.RECURSO, "contas:ler");

        for (Map<String, String> pedido : List.of(semPkce, plain)) {
            String destino = navegador.abre(autorizar(), pedido).headers().firstValue("Location").orElse("");
            assertThat(destino).startsWith(RETORNO + "?").contains("error=invalid_request").doesNotContain("code=");
        }
    }

    @Test
    void clienteDoClaudeCodeSoVoltaParaLocalhost8765() throws Exception {
        for (String outro : List.of("", "http://localhost:8766/callback", "http://localhost:8765/callback/",
                "http://localhost:8765/callback/extra", "http://localhost:8765/callback?a=1",
                "http://localhost:8765/outro", "http://localhost:8765", "https://localhost:8765/callback",
                "http://127.0.0.1:8765/callback", "http://outro.exemplo.test:8765/callback")) {
            HttpResponse<String> resposta = navegador.abre(autorizar(),
                    autorizacao(navegador.desafio(), "S256", outro, KeycloakDeTeste.RECURSO, "contas:ler"));

            assertThat(resposta.statusCode()).as(outro).isEqualTo(400);
            assertThat(resposta.headers().firstValue("Location")).as(outro).isEmpty();
        }
    }

    @Test
    void clienteDoClaudeCodeEPublicoESemSegredo() throws Exception {
        HttpResponse<String> resposta = navegador.envia(endpointDeToken(), Map.of(
                "grant_type", "client_credentials", "client_id", CLIENTE));

        assertThat((String) JsonPath.read(resposta.body(), "$.error")).isEqualTo("unauthorized_client");
        assertThat((String) JsonPath.read(resposta.body(), "$.error_description")).contains("Public client");
    }

    @Test
    void clienteDoClaudeCodeRecusaEscopoDesconhecidoESenhaErrada() throws Exception {
        String destino = navegador.abre(autorizar(),
                autorizacao(navegador.desafio(), "S256", RETORNO, KeycloakDeTeste.RECURSO, "admin:tudo"))
                .headers().firstValue("Location").orElse("");
        assertThat(destino).startsWith(RETORNO + "?").contains("error=invalid_scope").doesNotContain("code=");

        HttpResponse<String> tela = navegador.abre(autorizar(),
                autorizacao(navegador.desafio(), "S256", RETORNO, KeycloakDeTeste.RECURSO, "contas:ler"));
        HttpResponse<String> falha = navegador.enviaLogin(tela, "ana", "senha-errada");
        assertThat(falha.headers().firstValue("Location")).isEmpty();
    }

    private static Map<String, String> autorizacao(String desafio, String metodo, String retorno, String recurso,
            String escopo) {
        Map<String, String> pedido = new LinkedHashMap<>();
        pedido.put("client_id", CLIENTE);
        pedido.put("response_type", "code");
        pedido.put("redirect_uri", retorno);
        pedido.put("scope", escopo);
        pedido.put("state", "estado-do-teste");
        if (recurso != null) {
            pedido.put("resource", recurso);
        }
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

    private static String endpointDeToken() {
        return emissor() + "/protocol/openid-connect/token";
    }

    private static String entreAspas(String desafio, String parametro) {
        int inicio = desafio.indexOf(parametro + "=\"") + parametro.length() + 2;
        return desafio.substring(inicio, desafio.indexOf('"', inicio));
    }

    private static String caminho(String endereco) {
        return endereco.substring(System.getenv("URL_BANCO").length());
    }
}
