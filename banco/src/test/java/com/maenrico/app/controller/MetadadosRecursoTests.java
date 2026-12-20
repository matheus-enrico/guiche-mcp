package com.maenrico.app.controller;

import static com.maenrico.app.controller.ChamadaMcp.listarContas;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** O Claude Code procura os metadados (RFC 9728) pelo endereço do 401 ou pelo caminho do recurso. */
@SpringBootTest
@AutoConfigureMockMvc
class MetadadosRecursoTests {

    private static final String RAIZ = "/.well-known/oauth-protected-resource";
    private static final String ENDERECO_METADADOS = System.getenv("URL_BANCO") + RAIZ;

    @Autowired
    MockMvc mvc;

    @ParameterizedTest
    @ValueSource(strings = {RAIZ, RAIZ + "/mcp"})
    void metadadosSaoPublicosEDizemRecursoEmissorEEscopos(String caminho) throws Exception {
        String corpo = mvc.perform(get(caminho)).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();
        Map<String, Object> metadados = JsonPath.read(corpo, "$");

        assertThat(metadados).containsEntry("resource", System.getenv("URL_BANCO") + "/mcp");
        assertThat(metadados.get("authorization_servers")).isEqualTo(List.of(System.getenv("KEYCLOAK_ISSUER")));
        assertThat(metadados.get("scopes_supported")).isEqualTo(List.of("contas:ler", "extrato:ler"));
        assertThat(metadados.get("bearer_methods_supported")).isEqualTo(List.of("header"));
    }

    @Test
    void osDoisCaminhosRespondemOMesmoConteudoQualquerQueSejaOHost() throws Exception {
        String raiz = mvc.perform(get(RAIZ)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(publico(RAIZ + "/mcp", "localhost")).isEqualTo(raiz);
        assertThat(publico(RAIZ, "outro.exemplo.test")).isEqualTo(raiz);
        assertThat(publico(RAIZ + "/mcp", "outro.exemplo.test")).isEqualTo(raiz);
        assertThat(raiz).doesNotContain("outro.exemplo.test");
    }

    @ParameterizedTest
    @ValueSource(strings = {RAIZ, RAIZ + "/mcp"})
    void metadadosContinuamPublicosMesmoComTokenInvalidoNoCabecalho(String caminho) throws Exception {
        String esperado = mvc.perform(get(caminho)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String comTokenInvalido = mvc.perform(get(caminho).header(HttpHeaders.AUTHORIZATION, "Bearer invalido"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(comTokenInvalido).isEqualTo(esperado);
    }

    @Test
    void chamadaSemTokenOuComTokenInvalidoApontaParaOsMetadadosSemUsarOHostDoPedido() throws Exception {
        String desafioEsperado = "Bearer resource_metadata=\"" + ENDERECO_METADADOS + "\"";

        mvc.perform(listarContas()).andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, desafioEsperado))
                .andExpect(content().string(""));
        mvc.perform(comHostFalso(listarContas(), "outro.exemplo.test")).andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, desafioEsperado))
                .andExpect(content().string(""));
        mvc.perform(comHostFalso(get("/mcp"), "outro.exemplo.test")).andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, desafioEsperado))
                .andExpect(content().string(""));

        String desafioInvalido = mvc.perform(comHostFalso(listarContas(), "outro.exemplo.test")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-invalido"))
                .andExpect(status().isUnauthorized()).andExpect(content().string(""))
                .andReturn().getResponse().getHeader(HttpHeaders.WWW_AUTHENTICATE);
        assertThat(desafioInvalido).startsWith("Bearer ")
                .contains("resource_metadata=\"" + ENDERECO_METADADOS + "\"")
                .doesNotContain("outro.exemplo.test");
    }

    private String publico(String caminho, String host) throws Exception {
        return mvc.perform(comHostFalso(get(caminho), host))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private static MockHttpServletRequestBuilder comHostFalso(MockHttpServletRequestBuilder pedido, String host) {
        return pedido.header("Host", host + ":9999")
                .header("X-Forwarded-Host", host)
                .header("X-Forwarded-Proto", "https")
                .header("Forwarded", "host=" + host + ";proto=https")
                .with(requisicao -> {
                    requisicao.setScheme("https");
                    requisicao.setServerName(host);
                    requisicao.setServerPort(443);
                    return requisicao;
                });
    }
}
