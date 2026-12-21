package com.maenrico.app.controller;

import static com.maenrico.app.controller.ChamadaMcp.com;
import static com.maenrico.app.controller.ChamadaMcp.listarContas;
import static com.maenrico.app.controller.ChamadaMcp.mcp;
import static com.maenrico.app.controller.ChamadaMcp.verExtrato;
import static com.maenrico.app.controller.ChamadaMcp.verSaldo;
import static com.maenrico.app.controller.KeycloakDeTeste.token;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Provoca a falha de verdade, no banco, e confere os dois lados: o que a pessoa recebe e o que fica no log. */
@SpringBootTest(properties = {"spring.datasource.hikari.connection-timeout=1000",
    "spring.datasource.hikari.maximum-pool-size=2"})
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class ErroInternoTests {

    private static final BancoQueCai BANCO = cria();
    private static final String MENSAGEM = "Erro interno.\\nNão foi possível atender ao pedido agora. Tente de novo mais "
            + "tarde.";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate banco;

    @DynamicPropertySource
    static void passaPeloBancoQueCai(DynamicPropertyRegistry propriedades) {
        propriedades.add("spring.datasource.url", BANCO::url);
    }

    @AfterEach
    void voltaOBanco() throws IOException {
        BANCO.volta();
    }

    @ParameterizedTest
    @ValueSource(strings = {"listar_contas", "ver_saldo", "ver_extrato"})
    void bancoForaDoArRespondeMensagemSimplesEOLogDizOQueFalhouEOnde(String ferramenta, CapturedOutput log)
            throws Exception {
        String credencial = token("ana", "contas:ler extrato:ler");
        assertThat(chama(credencial, ferramenta)).contains("\"isError\":false");
        BANCO.cai();

        // As duas primeiras pegam as conexões que morreram; a terceira não consegue abrir outra.
        confereMensagem(chama(credencial, ferramenta));
        confereMensagem(chama(credencial, ferramenta));
        confereMensagem(chama(credencial, ferramenta));

        assertThat(log.getAll()).contains("Erro interno em " + ferramenta, "DataAccessResourceFailureException",
                "org.postgresql.util.PSQLException (SQLState 08006)", "CannotCreateTransactionException",
                "org.postgresql.util.PSQLException (SQLState 08001)", "at com.maenrico.app.service.");
        confereSemDadoNemToken(log, credencial);
    }

    /** Aqui o driver do PostgreSQL repete, na mensagem da exceção, o valor que não conseguiu ler. */
    @ParameterizedTest
    @ValueSource(strings = {"listar_contas", "ver_saldo", "ver_extrato"})
    @Transactional
    void erroDoBancoQueRepeteOValorNaoOLevaParaARespostaNemParaOLog(String ferramenta, CapturedOutput log)
            throws Exception {
        String credencial = token("ana", "contas:ler extrato:ler");
        banco.execute("DELETE FROM lancamento");
        if ("ver_extrato".equals(ferramenta)) {
            banco.execute("INSERT INTO lancamento (id, conta_numero, data, descricao, valor_centavos, direcao)"
                    + " VALUES (1, '1001-1', '2026-03-10', 'Farmácia Sigilosa', 7654321, 'saída')");
            banco.execute("ALTER TABLE lancamento DROP CONSTRAINT lancamento_valor_centavos_check");
            banco.execute("ALTER TABLE lancamento ALTER valor_centavos TYPE text USING valor_centavos || ' reais'");
        } else {
            banco.execute("ALTER TABLE conta ALTER saldo_centavos TYPE text USING '7654321 reais'");
        }

        String corpo = chama(credencial, ferramenta);

        confereMensagem(corpo);
        assertThat(log.getAll()).contains("Erro interno em " + ferramenta,
                "org.postgresql.util.PSQLException (SQLState 22003)", "at com.maenrico.app.service.");
        confereSemDadoNemToken(log, credencial);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "7654321 1001-1",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\", \"params\": \"7654321\"}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\", \"params\": {\"name\": \"7654321\"}}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\","
                + " \"params\": {\"name\": \"ver_saldo\", \"arguments\": \"1001-1\"}}",
        "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"1001-1\"}",
        "{\"1001-1\": 7654321}",
        "Sigilosa"})
    void pedidoMalformadoNaoRepeteNoLogOQueVeio(String pedido, CapturedOutput log) throws Exception {
        String credencial = token("ana", "contas:ler");

        mvc.perform(com(credencial, mcp(pedido)));

        confereSemDadoNemToken(log, credencial);
    }

    @Test
    void recusaEsperadaNaoViraErroNoLog(CapturedOutput log) throws Exception {
        String credencial = token("ana", "contas:ler");

        assertThat(texto(envia(credencial, verSaldo("{\"numero\": \"2001-1\"}")))).startsWith("Conta não encontrada.");
        assertThat(texto(envia(credencial, verSaldo("{\"numero\": \"x\"}")))).startsWith("Campo numero inválido.");
        assertThat(texto(envia(credencial, verExtrato("{\"numero\": \"1001-1\"}")))).startsWith("Acesso recusado.");

        assertThat(log.getAll()).doesNotContain("Erro interno");
    }

    private String chama(String credencial, String ferramenta) throws Exception {
        return envia(credencial, switch (ferramenta) {
            case "listar_contas" -> listarContas();
            case "ver_saldo" -> verSaldo("{\"numero\": \"1001-1\"}");
            default -> verExtrato("{\"numero\": \"1001-1\", \"dataInicial\": \"2026-03-10\","
                    + " \"dataFinal\": \"2026-03-10\"}");
        });
    }

    private String envia(String credencial, MockHttpServletRequestBuilder pedido) throws Exception {
        return mvc.perform(com(credencial, pedido)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }

    private static void confereMensagem(String corpo) {
        assertThat(corpo).isEqualTo("{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{\"content\":[{\"type\":\"text\","
                + "\"text\":\"" + MENSAGEM + "\"}],\"isError\":true}}");
    }

    private static void confereSemDadoNemToken(CapturedOutput log, String credencial) {
        assertThat(log.getAll()).doesNotContain("7654321", "76543", "Sigilosa", "1001-1", "1002-2", credencial,
                credencial.substring(credencial.lastIndexOf('.') + 1));
    }

    private static String texto(String corpo) {
        assertThat(JsonPath.<Boolean>read(corpo, "$.result.isError")).isTrue();
        return JsonPath.read(corpo, "$.result.content[0].text");
    }

    private static BancoQueCai cria() {
        try {
            return new BancoQueCai();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
