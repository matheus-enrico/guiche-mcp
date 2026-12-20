package com.maenrico.app.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.test.web.servlet.MockMvc;

/** O Claude Code procura os metadados (RFC 9728) pelo endereço do 401 ou pelo caminho do recurso. */
@SpringBootTest
@AutoConfigureMockMvc
class MetadadosRecursoTests {

    private static final String RAIZ = "/.well-known/oauth-protected-resource";

    @Autowired
    MockMvc mvc;

    @ParameterizedTest
    @ValueSource(strings = {RAIZ, RAIZ + "/mcp"})
    void metadadosSaoPublicosEDizemRecursoEmissorEEscopos(String caminho) throws Exception {
        Map<String, Object> metadados = JsonPath.read(publico(caminho, "localhost"), "$");

        assertThat(metadados).containsEntry("resource", System.getenv("URL_BANCO") + "/mcp");
        assertThat(metadados.get("authorization_servers")).isEqualTo(List.of(System.getenv("KEYCLOAK_ISSUER")));
        assertThat(metadados.get("scopes_supported")).isEqualTo(List.of("contas:ler", "extrato:ler"));
    }

    @Test
    void osDoisCaminhosRespondemOMesmoConteudoQualquerQueSejaOHost() throws Exception {
        String raiz = publico(RAIZ, "localhost");

        assertThat(publico(RAIZ + "/mcp", "localhost")).isEqualTo(raiz);
        assertThat(publico(RAIZ, "outro.exemplo.test")).isEqualTo(raiz);
        assertThat(publico(RAIZ + "/mcp", "outro.exemplo.test")).isEqualTo(raiz);
    }

    private String publico(String caminho, String host) throws Exception {
        return mvc.perform(get(caminho).header("Host", host)
                        .header("X-Forwarded-Host", host)
                        .header("X-Forwarded-Proto", "https")
                        .header("Forwarded", "host=" + host + ";proto=https"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }
}
