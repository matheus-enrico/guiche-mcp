package com.maenrico.app.controller;

import static com.maenrico.app.controller.ChamadaMcp.com;
import static com.maenrico.app.controller.ChamadaMcp.listarContas;
import static com.maenrico.app.controller.ChamadaMcp.listarFerramentas;
import static com.maenrico.app.controller.ChamadaMcp.verExtrato;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Só as chaves do Keycloak são imitadas: assim cada token sai com um único defeito, inclusive os que o Keycloak
 * de verdade não emite.
 */
@SpringBootTest
@AutoConfigureMockMvc
class TokenRecusadoTests {

    private static final String ANA = "11111111-1111-4111-8111-111111111111";
    private static final String PESSOA_SEM_CONTAS = "33333333-3333-4333-8333-333333333333";
    private static final RSAKey CHAVE = novaChave();
    private static final HttpServer CHAVES = servidorDeChaves();

    @Autowired
    MockMvc mvc;

    @DynamicPropertySource
    static void chaves(DynamicPropertyRegistry propriedades) {
        propriedades.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri",
                () -> "http://localhost:" + CHAVES.getAddress().getPort() + "/");
    }

    @AfterAll
    static void fecha() {
        CHAVES.stop(0);
    }

    @Test
    void aceitaOTokenSemDefeito() throws Exception {
        String corpo = mvc.perform(com(assinado(valido().build(), CHAVE), listarContas())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(corpo).contains("1001-1", "1002-2");
    }

    @Test
    void recusaChamadaSemToken() throws Exception {
        String corpo = mvc.perform(listarContas()).andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(corpo).isEmpty();
    }

    @Test
    void recusaTokenExpirado() throws Exception {
        recusa(valido().issueTime(daqui(-600)).expirationTime(daqui(-300)).build(), CHAVE);
    }

    @Test
    void tokenVencidoOuAusenteImpedeContinuarOExtrato() throws Exception {
        String bom = assinado(valido().claim("scope", "extrato:ler").build(), CHAVE);
        String primeira = mvc.perform(com(bom, verExtrato("{\"numero\": \"1001-1\", \"limite\": 1}")))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String codigo = JsonPath.read(JsonPath.<String>read(primeira, "$.result.content[0].text"),
                "$.codigoContinuacao");
        String continua = "{\"numero\": \"1001-1\", \"codigoContinuacao\": \"" + codigo + "\"}";
        JWTClaimsSet vencido = valido().claim("scope", "extrato:ler").issueTime(daqui(-600))
                .expirationTime(daqui(-300)).build();

        recusaBruto(com(assinado(vencido, CHAVE), verExtrato(continua)));
        recusaBruto(verExtrato(continua));
        mvc.perform(com(bom, verExtrato(continua))).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.isError").value(false));
    }

    @Test
    void recusaAssinaturaErrada() throws Exception {
        recusa(valido().build(), novaChave());
    }

    @Test
    void recusaOutroEmissor() throws Exception {
        recusa(valido().issuer("https://outro.exemplo.test/realms/outro").build(), CHAVE);
    }

    @Test
    void recusaTokenDestinadoAOutroEndereco() throws Exception {
        recusa(valido().audience("https://outro.exemplo.test/mcp").build(), CHAVE);
        recusa(valido().audience(KeycloakDeTeste.RECURSO + "/").build(), CHAVE);
        recusa(valido().audience((String) null).build(), CHAVE);
    }

    @Test
    void recusaTokenDestinadoTambemAOutroEndereco() throws Exception {
        String outro = "https://outro.exemplo.test/mcp";
        recusa(valido().audience(List.of(KeycloakDeTeste.RECURSO, outro)).build(), CHAVE);
        recusa(valido().audience(List.of(outro, KeycloakDeTeste.RECURSO)).build(), CHAVE);
        recusa(valido().audience(List.of(KeycloakDeTeste.RECURSO, KeycloakDeTeste.RECURSO)).build(), CHAVE);
        recusa(valido().audience(List.of(KeycloakDeTeste.RECURSO, "")).build(), CHAVE);
        recusa(valido().audience(KeycloakDeTeste.RECURSO.toUpperCase(Locale.ROOT)).build(), CHAVE);
        recusa(valido().audience(" " + KeycloakDeTeste.RECURSO + " ").build(), CHAVE);
        recusa(valido().claim("aud", 123).build(), CHAVE);
        recusa(valido().claim("aud", true).build(), CHAVE);
        recusa(valido().claim("aud", Map.of("url", KeycloakDeTeste.RECURSO)).build(), CHAVE);
    }

    @Test
    void aceitaAudienciaComoListaDeUmUnicoEndereco() throws Exception {
        String token = assinado(valido().audience(List.of(KeycloakDeTeste.RECURSO)).build(), CHAVE);
        String corpo = mvc.perform(com(token, listarContas())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(corpo).contains("1001-1", "1002-2");
    }

    @Test
    void naoTiraDoPedidoOEnderecoAceito() throws Exception {
        String token = assinado(valido().audience("https://outro.exemplo.test/mcp").build(), CHAVE);
        mvc.perform(com(token, listarContas()).header("Host", "outro.exemplo.test")
                .header("X-Forwarded-Host", "outro.exemplo.test")
                .header("X-Forwarded-Proto", "https")
                .header("Forwarded", "host=outro.exemplo.test;proto=https")
                .with(pedido -> {
                    pedido.setServerName("outro.exemplo.test");
                    return pedido;
                })).andExpect(status().isUnauthorized());
    }

    @Test
    void metadadosNaoUsamOEnderecoDoPedido() throws Exception {
        String desafio = mvc.perform(listarContas().header("Host", "outro.exemplo.test")
                .header("X-Forwarded-Host", "outro.exemplo.test")
                .header("X-Forwarded-Proto", "https")
                .header("Forwarded", "host=outro.exemplo.test;proto=https"))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getHeader("WWW-Authenticate");
        assertThat(desafio).contains("\"" + System.getenv("URL_BANCO") + "/.well-known/oauth-protected-resource\"");
        mvc.perform(get("/.well-known/oauth-protected-resource").header("Host", "outro.exemplo.test")
                .header("X-Forwarded-Host", "outro.exemplo.test")
                .header("X-Forwarded-Proto", "https")
                .header("Forwarded", "host=outro.exemplo.test;proto=https"))
                .andExpect(jsonPath("$.resource").value(KeycloakDeTeste.RECURSO));
    }

    @Test
    void recusaTokenQueNaoDizQuemEAPessoa() throws Exception {
        recusa(valido().subject(null).build(), CHAVE);
        recusa(valido().subject("").build(), CHAVE);
        recusa(valido().subject("ana").build(), CHAVE);
    }

    @Test
    void recusaTokenSemAssinaturaMalformadoOuNaQueryString() throws Exception {
        String semAssinatura = new PlainJWT(valido().build()).serialize();
        recusaBruto(com(semAssinatura, listarContas()));
        recusaBruto(listarContas().header(HttpHeaders.AUTHORIZATION, "Bearer nao-e-jwt"));
        recusaBruto(listarContas().header(HttpHeaders.AUTHORIZATION, "Bearer "));
        recusaBruto(listarContas().header(HttpHeaders.AUTHORIZATION, "Basic dGVzdGU6dGVzdGU="));
        recusaBruto(listarContas().queryParam("access_token", assinado(valido().build(), CHAVE)));
        recusaBruto(listarFerramentas());
        recusaBruto(get("/mcp"));
    }

    @Test
    void recusaTokenSemEmissorAntesDaValidadeOuComAudienciaParcial() throws Exception {
        recusa(valido().issuer(null).build(), CHAVE);
        recusa(valido().notBeforeTime(daqui(300)).build(), CHAVE);
        recusa(valido().audience(System.getenv("URL_BANCO")).build(), CHAVE);
        recusa(valido().audience(KeycloakDeTeste.RECURSO + "/extra").build(), CHAVE);
        recusa(valido().audience(List.of()).build(), CHAVE);
    }

    @Test
    void pessoaSemContasRecebeListaVaziaSemVerContasDeOutras() throws Exception {
        String token = assinado(valido().subject(PESSOA_SEM_CONTAS).build(), CHAVE);
        String corpo = mvc.perform(com(token, listarContas())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat((Boolean) JsonPath.read(corpo, "$.result.isError")).isFalse();
        assertThat((String) JsonPath.read(corpo, "$.result.content[0].text")).isEqualTo("{\"contas\":[]}");
        assertThat(corpo).doesNotContain("1001-1", "1002-2", "2001-1");
    }

    @Test
    void semPermissaoARespostaEIgualParaQuemTemEQuemNaoTemContas() throws Exception {
        String deAna = mvc.perform(com(assinado(valido().claim("scope", "profile").build(), CHAVE), listarContas()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String deQuemNaoTem = mvc.perform(com(
                        assinado(valido().subject(PESSOA_SEM_CONTAS).claim("scope", "profile").build(), CHAVE),
                        listarContas()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat((Boolean) JsonPath.read(deAna, "$.result.isError")).isTrue();
        assertThat(deQuemNaoTem).isEqualTo(deAna);
        assertThat(deAna).doesNotContain("1001-1", "1002-2", "2001-1");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "extrato:ler", "contas", "contas:ler:tudo", "meus:contas:ler"})
    void recusaEscopoVazioOuDiferenteDeContasLer(String escopo) throws Exception {
        String corpo = mvc.perform(com(assinado(valido().claim("scope", escopo).build(), CHAVE), listarContas()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat((Boolean) JsonPath.read(corpo, "$.result.isError")).isTrue();
        assertThat(corpo).doesNotContain("1001-1", "1002-2", "2001-1");
    }

    @Test
    void recusaTokenSemClaimDeEscopoEAceitaQuandoHaMultiplosEscoposComContasLer() throws Exception {
        String semEscopo = mvc.perform(com(assinado(valido().claim("scope", null).build(), CHAVE), listarContas()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat((Boolean) JsonPath.read(semEscopo, "$.result.isError")).isTrue();
        assertThat(semEscopo).doesNotContain("1001-1", "1002-2", "2001-1");

        String multiplos = mvc.perform(com(
                        assinado(valido().claim("scope", "profile contas:ler extrato:ler").build(), CHAVE),
                        listarContas()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat((Boolean) JsonPath.read(multiplos, "$.result.isError")).isFalse();
        assertThat((String) JsonPath.read(multiplos, "$.result.content[0].text"))
                .isEqualTo(ListarContasTests.CONTAS_DE_ANA);
    }

    private void recusa(JWTClaimsSet dados, RSAKey chave) throws Exception {
        recusaBruto(com(assinado(dados, chave), listarContas()));
    }

    private void recusaBruto(MockHttpServletRequestBuilder pedido) throws Exception {
        String corpo = mvc.perform(pedido).andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(corpo).isEmpty();
    }

    private static JWTClaimsSet.Builder valido() {
        return new JWTClaimsSet.Builder().issuer(System.getenv("KEYCLOAK_ISSUER")).subject(ANA)
                .audience(KeycloakDeTeste.RECURSO).claim("scope", "contas:ler")
                .issueTime(daqui(0)).expirationTime(daqui(300));
    }

    private static Date daqui(long segundos) {
        return Date.from(Instant.now().plusSeconds(segundos));
    }

    private static String assinado(JWTClaimsSet dados, RSAKey chave) throws JOSEException {
        SignedJWT token = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("teste").build(), dados);
        token.sign(new RSASSASigner(chave));
        return token.serialize();
    }

    private static RSAKey novaChave() {
        try {
            return new RSAKeyGenerator(2048).keyID("teste").generate();
        } catch (JOSEException erro) {
            throw new IllegalStateException(erro);
        }
    }

    private static HttpServer servidorDeChaves() {
        try {
            byte[] corpo = new JWKSet(CHAVE.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            HttpServer servidor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            servidor.createContext("/", troca -> {
                troca.getResponseHeaders().add("Content-Type", "application/json");
                troca.sendResponseHeaders(200, corpo.length);
                troca.getResponseBody().write(corpo);
                troca.close();
            });
            servidor.start();
            return servidor;
        } catch (IOException erro) {
            throw new IllegalStateException(erro);
        }
    }
}
