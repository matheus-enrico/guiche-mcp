package com.maenrico.app.controller;

import static com.maenrico.app.controller.ChamadaMcp.listarContas;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** Garante que metadados e 401 usam o endereço configurado em URL_BANCO, e não localhost nem o Host do pedido. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "banco.url=https://guiche.exemplo.test")
class MetadadosOutroEnderecoTests {

    private static final String ENDERECO = "https://guiche.exemplo.test";

    @Autowired
    MockMvc mvc;

    @Test
    void desafio401EMetadadosSeguemUrlBancoConfigurada() throws Exception {
        mvc.perform(listarContas().header("Host", "localhost:8080"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE,
                        "Bearer resource_metadata=\"" + ENDERECO + "/.well-known/oauth-protected-resource\""));

        for (String caminho : List.of("/.well-known/oauth-protected-resource",
                "/.well-known/oauth-protected-resource/mcp")) {
            String corpo = mvc.perform(get(caminho).header("Host", "localhost:8080"))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            Map<String, Object> metadados = JsonPath.read(corpo, "$");
            assertThat(metadados).containsEntry("resource", ENDERECO + "/mcp");
            assertThat(metadados.get("authorization_servers")).isEqualTo(List.of(System.getenv("KEYCLOAK_ISSUER")));
            assertThat(metadados.get("scopes_supported")).isEqualTo(List.of("contas:ler", "extrato:ler"));
        }
    }
}
