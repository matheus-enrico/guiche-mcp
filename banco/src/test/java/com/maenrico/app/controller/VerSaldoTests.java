package com.maenrico.app.controller;

import static com.maenrico.app.controller.ChamadaMcp.com;
import static com.maenrico.app.controller.ChamadaMcp.listarFerramentas;
import static com.maenrico.app.controller.ChamadaMcp.mcp;
import static com.maenrico.app.controller.ChamadaMcp.verSaldo;
import static com.maenrico.app.controller.KeycloakDeTeste.token;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class VerSaldoTests {

    static final String NUMERO_INVALIDO = "Campo numero inválido.\nInforme o número da conta com dígitos, hífen e um "
            + "dígito, até 20 caracteres. Exemplo: 1001-1.";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate banco;

    @Test
    void contaDaPessoaDevolveOSaldoExatoEmReais() throws Exception {
        assertThat(texto(chama("ana", "contas:ler", "{\"numero\": \"1001-1\"}")))
                .isEqualTo("{\"numero\":\"1001-1\",\"saldo\":\"1234.56\",\"moeda\":\"BRL\"}");
    }

    @ParameterizedTest
    @CsvSource({"0, 0.00", "5, 0.05", "10, 0.10", "-5, -0.05", "-123456, -1234.56",
        "9007199254740993, 90071992547409.93", "9223372036854775807, 92233720368547758.07"})
    void saldoNaoPerdeCentavoNenhum(long centavos, String saldo) throws Exception {
        banco.update("UPDATE conta SET saldo_centavos = ? WHERE numero = '1002-2'", centavos);

        assertThat(texto(chama("ana", "contas:ler", "{\"numero\": \"1002-2\"}")))
                .isEqualTo("{\"numero\":\"1002-2\",\"saldo\":\"" + saldo + "\",\"moeda\":\"BRL\"}");
    }

    @Test
    void contaDeOutraPessoaEContaInexistenteTemAMesmaResposta() throws Exception {
        String deBia = chama("ana", "contas:ler", "{\"numero\": \"2001-1\"}");

        confereErro(deBia, "Conta não encontrada.\nNenhuma conta da pessoa autenticada tem esse número.");
        assertThat(chama("ana", "contas:ler", "{\"numero\": \"9999-9\"}")).isEqualTo(deBia);
        assertThat(texto(chama("bia", "contas:ler", "{\"numero\": \"2001-1\"}"))).contains("\"987.65\"");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "null", "{\"numero\": null}", "{\"numero\": \"\"}", "{\"numero\": \"  \"}",
        "{\"numero\": 98765}", "{\"numero\": true}", "{\"numero\": {\"segredo\": \"1001-1\"}}",
        "{\"numero\": [\"1001-1\"]}", "{\"numero\": \"segredo\"}", "{\"numero\": \"10011\"}",
        "{\"numero\": \"1001-12\"}", "{\"numero\": \" 1001-1\"}", "{\"numero\": \"1001-1\\n\"}",
        "{\"numero\": \"1001-1\\u0000\"}", "{\"numero\": \"1234567890123456789-1\"}",
        "{\"conta\": \"1001-1\"}"})
    void numeroInvalidoDizOCampoEOQueCorrigirSemRepetirOEnviado(String argumentos) throws Exception {
        confereErro(chama("ana", "contas:ler", argumentos), NUMERO_INVALIDO);
    }

    @Test
    void semArgumentosTambemDizOCampo() throws Exception {
        confereErro(corpo(com(token("ana", "contas:ler"), mcp("""
                {"jsonrpc": "2.0", "id": 1, "method": "tools/call", "params": {"name": "ver_saldo"}}"""))),
                NUMERO_INVALIDO);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"numero\": \"1001-1\"}", "{\"numero\": \"2001-1\"}", "{\"numero\": \"9999-9\"}",
        "{\"numero\": \"segredo\"}", "{\"numero\": 98765}", "{\"numero\": null}", "{}"})
    void semAPermissaoRecusaAntesDeOlharONumero(String argumentos) throws Exception {
        confereErro(chama("ana", "profile", argumentos),
                "Acesso recusado.\nO token não tem a permissão contas:ler.");
    }

    @Test
    void identificadorDePessoaEnviadoPeloAgenteNaoMudaDeQuemEAConta() throws Exception {
        String pessoaBia = "\"pessoaId\": \"22222222-2222-4222-8222-222222222222\"";

        confereErro(chama("ana", "contas:ler", "{\"numero\": \"2001-1\", " + pessoaBia + "}"),
                "Conta não encontrada.\nNenhuma conta da pessoa autenticada tem esse número.");
        assertThat(texto(chama("ana", "contas:ler", "{\"numero\": \"1001-1\", " + pessoaBia + "}")))
                .contains("\"1234.56\"");
    }

    @Test
    void numeroNoLimiteDeVinteCaracteresEAceito() throws Exception {
        banco.update("INSERT INTO conta (numero, pessoa_id, tipo, saldo_centavos)"
                + " VALUES ('123456789012345678-1', '11111111-1111-4111-8111-111111111111', 'corrente', 101)");

        assertThat(texto(chama("ana", "contas:ler", "{\"numero\": \"123456789012345678-1\"}")))
                .isEqualTo("{\"numero\":\"123456789012345678-1\",\"saldo\":\"1.01\",\"moeda\":\"BRL\"}");
    }

    @Test
    void ferramentaEParametroSaoDescritosParaOAgente() throws Exception {
        String catalogo = corpo(com(token("ana", "contas:ler"), listarFerramentas()));
        String ferramenta = "$.result.tools[?(@.name == 'ver_saldo')]";

        assertThat(JsonPath.<List<String>>read(catalogo, ferramenta + ".description").getFirst())
                .contains("saldo", "BRL", "listar_contas");
        Map<String, Object> entrada = JsonPath.<List<Map<String, Object>>>read(catalogo, ferramenta + ".inputSchema")
                .getFirst();
        assertThat(entrada).containsEntry("required", List.of("numero"));
        assertThat(JsonPath.<Map<String, Object>>read(entrada, "$.properties")).containsOnlyKeys("numero");
        assertThat(JsonPath.<String>read(entrada, "$.properties.numero.type")).isEqualTo("string");
        assertThat(JsonPath.<String>read(entrada, "$.properties.numero.description")).contains("1001-1");
    }

    private static void confereErro(String corpo, String mensagem) {
        assertThat(JsonPath.<Boolean>read(corpo, "$.result.isError")).isTrue();
        assertThat(JsonPath.<List<Object>>read(corpo, "$.result.content")).hasSize(1);
        assertThat(texto(corpo)).isEqualTo(mensagem);
        assertThat(corpo).doesNotContain("segredo", "98765");
    }

    private static String texto(String corpo) {
        return JsonPath.read(corpo, "$.result.content[0].text");
    }

    private String chama(String pessoa, String permissao, String argumentos) throws Exception {
        return corpo(com(token(pessoa, permissao), verSaldo(argumentos)));
    }

    private String corpo(MockHttpServletRequestBuilder pedido) throws Exception {
        return mvc.perform(pedido).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
