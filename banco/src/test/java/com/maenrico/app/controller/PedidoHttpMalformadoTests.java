package com.maenrico.app.controller;

import static com.maenrico.app.controller.KeycloakDeTeste.token;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;

/**
 * Pedido que nem chega à aplicação, porque o Tomcat não consegue lê-lo. Sobe outro servidor a cada caso: o Tomcat só
 * registra o primeiro pedido malformado depois de iniciar.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD)
@ExtendWith(OutputCaptureExtension.class)
class PedidoHttpMalformadoTests {

    @LocalServerPort
    int porta;

    @ParameterizedTest
    @ValueSource(strings = {
        "POST /mcp HTTP/1.1\r\nHost: localhost\r\nAuthorization Bearer TOKEN\r\nContent-Length: 0\r\n",
        "GET /mcp?conta={1001-1} HTTP/1.1\r\nHost: localhost\r\nAuthorization: Bearer TOKEN\r\n"})
    void naoExpoeDetalheNemDeixaTokenOuContaNoLog(String pedido, CapturedOutput log) throws Exception {
        String credencial = token("ana", "contas:ler");

        String resposta = envia(pedido.replace("TOKEN", credencial) + "Connection: close\r\n\r\n");

        assertThat(resposta).startsWith("HTTP/1.1 400").doesNotContain("Exception", "java", "org.", "Tomcat",
                "1001-1", credencial);
        assertThat(log.getAll().contains(credencial)).as("token no log").isFalse();
        assertThat(log.getAll().contains("1001-1")).as("número de conta no log").isFalse();
    }

    /** O Tomcat lê este pedido, mas registra o cookie que não conseguiu entender. */
    @Test
    void cookieMalformadoNaoDeixaTokenOuContaNoLog(CapturedOutput log) throws Exception {
        String credencial = token("ana", "contas:ler");

        envia("GET /mcp HTTP/1.1\r\nHost: localhost\r\nAuthorization: Bearer " + credencial
                + "\r\nCookie: conta=1001-1\"" + credencial + "\"x\r\nConnection: close\r\n\r\n");

        assertThat(log.getAll().contains(credencial)).as("token no log").isFalse();
        assertThat(log.getAll().contains("1001-1")).as("número de conta no log").isFalse();
    }

    private String envia(String pedido) throws Exception {
        try (Socket conexao = new Socket(InetAddress.getLoopbackAddress(), porta)) {
            conexao.setSoTimeout(10_000);
            conexao.getOutputStream().write(pedido.getBytes(StandardCharsets.US_ASCII));
            return new String(conexao.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
