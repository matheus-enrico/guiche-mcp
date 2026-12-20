package com.maenrico.app.controller;

import static com.maenrico.app.controller.ChamadaMcp.com;
import static com.maenrico.app.controller.ChamadaMcp.listarContas;
import static com.maenrico.app.controller.ChamadaMcp.listarContasSemArgumentos;
import static com.maenrico.app.controller.ChamadaMcp.listarFerramentas;
import static com.maenrico.app.controller.KeycloakDeTeste.mudaCadastro;
import static com.maenrico.app.controller.KeycloakDeTeste.token;
import static com.maenrico.app.controller.KeycloakDeTeste.tokenSemRecurso;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
class ListarContasTests {

    static final String CONTAS_DE_ANA = """
            {"contas":[{"numero":"1001-1","tipo":"corrente"},{"numero":"1002-2","tipo":"poupança"}]}""";
    static final String CONTAS_DE_BIA = """
            {"contas":[{"numero":"2001-1","tipo":"corrente"}]}""";

    @Autowired
    MockMvc mvc;

    @Test
    void cadaPessoaRecebeSoAsContasDela() throws Exception {
        assertThat(texto(com(token("ana", "contas:ler"), listarContas()))).isEqualTo(CONTAS_DE_ANA);
        assertThat(texto(com(token("bia", "contas:ler"), listarContas()))).isEqualTo(CONTAS_DE_BIA);
    }

    @Test
    void semAPermissaoRecusaSemRevelarSeExistemContas() throws Exception {
        String deAna = corpo(com(token("ana", "profile"), listarContas()));

        assertThat((Boolean) JsonPath.read(deAna, "$.result.isError")).isTrue();
        // A biblioteca MCP repete a mensagem numa segunda linha.
        assertThat(((String) JsonPath.read(deAna, "$.result.content[0].text")).lines().distinct())
                .containsExactly("Acesso recusado: o token não tem a permissão contas:ler.");
        assertThat(corpo(com(token("bia", "profile"), listarContas()))).isEqualTo(deAna);
    }

    @Test
    void identificadorDePessoaNoPedidoNaoMudaAIdentidade() throws Exception {
        String bia = "22222222-2222-4222-8222-222222222222";
        MockHttpServletRequestBuilder pedido = listarContas("""
                {"pessoa_id": "%1$s", "pessoaId": "%1$s", "sub": "%1$s"}""".formatted(bia))
                .queryParam("pessoa_id", bia).header("X-Pessoa-Id", bia);

        String resposta = corpo(com(token("ana", "contas:ler"), pedido));

        assertThat(resposta).doesNotContain("2001-1");
        assertThat((String) JsonPath.read(resposta, "$.result.content[0].text")).isEqualTo(CONTAS_DE_ANA);
    }

    @Test
    void recusaTokenDoKeycloakPedidoSemOEnderecoDoServidor() throws Exception {
        mvc.perform(com(tokenSemRecurso("ana", "contas:ler"), listarContas())).andExpect(status().isUnauthorized());
    }

    @Test
    void aPessoaNaoConsegueTrocarAPropriaIdentidadeNoKeycloak() throws Exception {
        ResponseEntity<String> troca = mudaCadastro("ana", Map.of("username", "ana", "email", "ana@exemplo.test",
                "firstName", "Ana", "lastName", "Teste",
                "attributes", Map.of("pessoa_id", List.of("22222222-2222-4222-8222-222222222222"))));

        assertThat(troca.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(troca.getBody()).contains("pessoa_id", "error-user-attribute-read-only");
        assertThat(texto(com(token("ana", "contas:ler"), listarContas()))).isEqualTo(CONTAS_DE_ANA);
    }

    @Test
    void anunciaFerramentaSemParametroDeIdentidadeEAceitaChamadaSemArgumentos() throws Exception {
        String token = token("ana", "contas:ler");
        String catalogo = corpo(com(token, listarFerramentas()));

        List<String> nomes = JsonPath.read(catalogo, "$.result.tools[*].name");
        Map<String, Object> propriedades = JsonPath.read(catalogo, "$.result.tools[0].inputSchema.properties");
        assertThat(nomes).containsExactly("listar_contas");
        assertThat(propriedades).isEmpty();
        assertThat(texto(com(token, listarContasSemArgumentos()))).isEqualTo(CONTAS_DE_ANA);
    }

    @Test
    void tokenEmitidoPeloKeycloakTemValidadeDeCincoMinutos() throws Exception {
        var claims = SignedJWT.parse(token("ana", "contas:ler")).getJWTClaimsSet();
        Duration validade = Duration.between(claims.getIssueTime().toInstant(), claims.getExpirationTime().toInstant());
        assertThat(validade).isEqualTo(Duration.ofMinutes(5));
    }

    private String texto(MockHttpServletRequestBuilder pedido) throws Exception {
        return JsonPath.read(corpo(pedido), "$.result.content[0].text");
    }

    private String corpo(MockHttpServletRequestBuilder pedido) throws Exception {
        return mvc.perform(pedido).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }
}
