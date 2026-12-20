package com.maenrico.app.controller;

import java.util.Map;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

/** Fala com o Keycloak da esteira. A senha das pessoas inventadas é o próprio nome. */
final class KeycloakDeTeste {

    static final String RECURSO = System.getenv("URL_BANCO") + "/mcp";
    private static final RestClient HTTP = RestClient.create(System.getenv("KEYCLOAK_ISSUER"));

    private KeycloakDeTeste() {
    }

    static String token(String pessoa, String escopo) {
        MultiValueMap<String, String> pedido = login("testes", pessoa);
        pedido.add("scope", escopo);
        pedido.add("resource", RECURSO);
        return pede(pedido);
    }

    static String tokenSemRecurso(String pessoa, String escopo) {
        MultiValueMap<String, String> pedido = login("testes", pessoa);
        pedido.add("scope", escopo);
        return pede(pedido);
    }

    /** A pessoa muda o próprio cadastro, como faria pela tela de conta do Keycloak. */
    static ResponseEntity<String> mudaCadastro(String pessoa, Map<String, Object> cadastro) {
        return HTTP.post().uri("/account/").contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON)
                .headers(cabecalhos -> cabecalhos.setBearerAuth(pede(login("testes-conta", pessoa))))
                .body(cadastro).retrieve()
                .onStatus(HttpStatusCode::isError, (pedido, resposta) -> { })
                .toEntity(String.class);
    }

    private static MultiValueMap<String, String> login(String cliente, String pessoa) {
        MultiValueMap<String, String> pedido = new LinkedMultiValueMap<>();
        pedido.add("grant_type", "password");
        pedido.add("client_id", cliente);
        pedido.add("username", pessoa);
        pedido.add("password", pessoa);
        return pedido;
    }

    private static String pede(MultiValueMap<String, String> pedido) {
        return (String) HTTP.post().uri("/protocol/openid-connect/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(pedido)
                .retrieve().body(Map.class).get("access_token");
    }
}
