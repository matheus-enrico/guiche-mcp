package com.maenrico.app.controller;

import static com.maenrico.app.controller.ChamadaMcp.com;
import static com.maenrico.app.controller.ChamadaMcp.mcp;
import static com.maenrico.app.controller.KeycloakDeTeste.token;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class PedidoMalformadoTests {

    @Autowired
    MockMvc mvc;

    @ParameterizedTest
    @ValueSource(strings = {
        "{bad-segredo", "", "{}", "segredo", "null", "[]", "[{\"segredo\": 1}]", "{\"segredo\": 1}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"result\": {\"segredo\": 1}}",
        "{\"jsonrpc\": \"2.0\", \"id\": {\"segredo\": 1}, \"method\": \"tools/list\"}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\"}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\", \"params\": \"segredo\"}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\", \"params\": {}}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\","
                + " \"params\": {\"name\": \"listar_contas\", \"arguments\": \"segredo\"}}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\", \"params\": {\"name\": \"segredo\"}}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"initialize\", \"params\": \"segredo\"}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"segredo\"}"})
    void erroEhCurtoNoFormatoJsonRpcESemDetalheTecnico(String pedido) throws Exception {
        MockHttpServletResponse resposta = envia(pedido);

        String corpo = resposta.getContentAsString(StandardCharsets.UTF_8);
        assertThat(corpo).hasSizeLessThan(300).doesNotContainIgnoringCase("segredo")
                .doesNotContain("stackTrace", "cause", ".java", "java.", "io.modelcontextprotocol", "org.springframework");
        assertThat((String) JsonPath.read(corpo, "$.jsonrpc")).isEqualTo("2.0");
        assertThat((Integer) JsonPath.read(corpo, "$.error.code")).isNegative();
        assertThat((String) JsonPath.read(corpo, "$.error.message")).isNotBlank();
    }

    @Test
    void pedidoGrandeDemaisTambemNaoTrazDetalheTecnico() throws Exception {
        String corpo = envia("{\"a\": \"" + "x".repeat(17 * 1024 * 1024) + "\"}").getContentAsString();
        assertThat(corpo).hasSizeLessThan(300).doesNotContain("stackTrace", "xxx");
    }

    private MockHttpServletResponse envia(String corpo) throws Exception {
        return mvc.perform(com(token("ana", "contas:ler"), mcp(corpo))).andReturn().getResponse();
    }
}
