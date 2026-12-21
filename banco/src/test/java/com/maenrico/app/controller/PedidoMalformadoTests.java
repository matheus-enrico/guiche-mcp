package com.maenrico.app.controller;

import static com.maenrico.app.controller.ChamadaMcp.com;
import static com.maenrico.app.controller.ChamadaMcp.mcp;
import static com.maenrico.app.controller.KeycloakDeTeste.token;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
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
        "{\"id\": 1, \"method\": \"tools/list\"}",
        "{\"jsonrpc\": \"2.0\", \"id\": null, \"method\": \"tools/list\"}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"result\": {\"segredo\": 1}}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"error\": {\"code\": -32000, \"message\": \"segredo\"}}",
        "{\"jsonrpc\": \"2.0\", \"id\": {\"segredo\": 1}, \"method\": \"tools/list\"}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\"}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\", \"params\": \"segredo\"}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\", \"params\": null}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\", \"params\": [\"segredo\"]}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\", \"params\": {}}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\", \"params\": {\"name\": null}}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\", \"params\": {\"name\": \"\"}}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\", \"params\": {\"name\": {\"segredo\": 1}}}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\","
                + " \"params\": {\"name\": \"listar_contas\", \"arguments\": \"segredo\"}}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\","
                + " \"params\": {\"name\": \"listar_contas\", \"arguments\": [\"segredo\"]}}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\","
                + " \"params\": {\"name\": \"listar_contas\", \"arguments\": 123}}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\","
                + " \"params\": {\"name\": \"ver_saldo\", \"arguments\": \"segredo\"}}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\","
                + " \"params\": {\"name\": \"ver_saldo\", \"arguments\": [\"segredo\"]}}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\","
                + " \"params\": {\"name\": \"ver_saldo\", \"arguments\": 123}}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\", \"params\": {\"name\": \"segredo\"}}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"initialize\", \"params\": null}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"initialize\", \"params\": \"segredo\"}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"initialize\","
                + " \"params\": {\"protocolVersion\": {\"segredo\": 1}}}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"resources/read\","
                + " \"params\": {\"uri\": \"file:///segredo\"}}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": null}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": 123}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"segredo\"}"})
    void erroEhCurtoNoFormatoJsonRpcESemDetalheTecnico(String pedido) throws Exception {
        confereErroJsonRpcLimpo(envia(pedido).getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    void pedidoGrandeOuMuitoAninhadoTambemNaoTrazDetalheTecnico() throws Exception {
        MockHttpServletResponse grande = envia("{\"a\": \"" + "x".repeat(17 * 1024 * 1024) + "\"}");
        assertThat(grande.getStatus()).isEqualTo(413);
        assertThat(grande.getContentAsString(StandardCharsets.UTF_8)).isEmpty();

        String aninhado = envia("{\"a\":".repeat(1500) + "1" + "}".repeat(1500))
                .getContentAsString(StandardCharsets.UTF_8);
        confereErroJsonRpcLimpo(aninhado);
    }

    @Test
    void cabecalhosOuMetodoHttpIncorretosTambemNaoVazamDetalheTecnico() throws Exception {
        String credencial = token("ana", "contas:ler");

        String textoPuro = mvc.perform(com(credencial, post("/mcp").contentType(MediaType.TEXT_PLAIN)
                        .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM).content("segredo")))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        confereErroJsonRpcLimpo(textoPuro);

        String semContentType = mvc.perform(com(credencial, post("/mcp")
                        .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM).content("segredo")))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        confereErroJsonRpcLimpo(semContentType);

        String charsetInvalido = mvc.perform(com(credencial, post("/mcp")
                        .contentType("application/json; charset=invalido")
                        .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM).content("{\"segredo\": 1}")))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        confereErroJsonRpcLimpo(charsetInvalido);

        String bytesInvalidos = mvc.perform(com(credencial, post("/mcp").contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
                        .content(new byte[] {(byte) 0xff, (byte) 0xfe, (byte) 0xfd})))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        confereErroJsonRpcLimpo(bytesInvalidos);

        String semAccept = mvc.perform(com(credencial, post("/mcp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/list\"}")))
                .andExpect(status().isBadRequest()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(semAccept).isEmpty();

        String soJsonNoAccept = mvc.perform(com(credencial, post("/mcp").contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/list\"}")))
                .andExpect(status().isBadRequest()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(soJsonNoAccept).isEmpty();

        String getComToken = mvc.perform(com(credencial, get("/mcp").accept(MediaType.TEXT_EVENT_STREAM)))
                .andExpect(status().isMethodNotAllowed()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(getComToken).isEmpty();
    }

    private static void confereErroJsonRpcLimpo(String corpo) {
        assertThat(corpo).hasSizeLessThan(300).doesNotContainIgnoringCase("segredo")
                .doesNotContain("stackTrace", "cause", ".java", "java.", "Exception",
                        "tools.jackson", "io.modelcontextprotocol", "org.springframework", "com.maenrico");
        assertThat((String) JsonPath.read(corpo, "$.jsonrpc")).isEqualTo("2.0");
        assertThat((Map<String, Object>) JsonPath.read(corpo, "$.error")).containsOnlyKeys("code", "message");
        assertThat((Integer) JsonPath.read(corpo, "$.error.code")).isNegative();
        assertThat((String) JsonPath.read(corpo, "$.error.message")).isNotBlank();
    }

    private MockHttpServletResponse envia(String corpo) throws Exception {
        return mvc.perform(com(token("ana", "contas:ler"), mcp(corpo))).andReturn().getResponse();
    }
}
