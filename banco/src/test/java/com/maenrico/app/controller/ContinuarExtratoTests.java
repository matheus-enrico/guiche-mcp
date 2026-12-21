package com.maenrico.app.controller;

import static com.maenrico.app.controller.ChamadaMcp.com;
import static com.maenrico.app.controller.ChamadaMcp.verExtrato;
import static com.maenrico.app.controller.KeycloakDeTeste.token;
import static com.maenrico.app.controller.VerExtratoTests.confereDias;
import static com.maenrico.app.controller.VerExtratoTests.confereErro;
import static com.maenrico.app.controller.VerExtratoTests.descricoes;
import static com.maenrico.app.controller.VerExtratoTests.texto;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Nove lançamentos em quatro dias, com empates de data em que a ordem dos ids não é a de gravação. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ContinuarExtratoTests {

    private static final String RECUSADO = "Código de continuação recusado.\nEnvie o codigoContinuacao exatamente como "
            + "veio na última resposta, com o mesmo numero e sem datas. Se não der certo, recomece a consulta sem o "
            + "código.";
    private static final String PERIODO = ", \"dataInicial\": \"2026-03-09\", \"dataFinal\": \"2026-03-12\"";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate banco;

    @MockitoSpyBean
    Clock relogio;

    @BeforeEach
    void soOsLancamentosDesteTeste() {
        banco.update("DELETE FROM lancamento");
        doReturn(Instant.parse("2026-03-13T02:59:59Z")).when(relogio).instant();
        lancamento(10, "2026-03-10");
        lancamento(9, "2026-03-10");
        lancamento(100, "2026-03-10");
        lancamento(2, "2026-03-10");
        lancamento(3, "2026-03-11");
        lancamento(50, "2026-03-11");
        lancamento(1, "2026-03-11");
        lancamento(4, "2026-03-12");
        lancamento(200, "2026-03-09");
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 8})
    void seguirOsCodigosTrazTodosOsLancamentosUmaVezSoNaOrdem(int limite) throws Exception {
        List<String> vistos = new ArrayList<>();
        String pagina = extrato(PERIODO + ", \"limite\": " + limite);
        vistos.addAll(descricoes(pagina));
        while (JsonPath.<Boolean>read(pagina, "$.haMais")) {
            assertThat(descricoes(pagina)).hasSize(limite);
            assertThat(JsonPath.<String>read(pagina, "$.aviso")).isEqualTo("Há mais lançamentos neste período. Para "
                    + "ver os próximos, repita o pedido com o mesmo numero e este codigoContinuacao.");
            pagina = extrato(", \"limite\": " + limite + continua(pagina));
            vistos.addAll(descricoes(pagina));
            assertThat(vistos).as("lançamentos repetidos").doesNotHaveDuplicates();
        }

        assertThat(vistos).containsExactly("4", "50", "3", "1", "100", "10", "9", "2", "200");
        assertThat(pagina).doesNotContain("codigoContinuacao", "aviso");
    }

    /** O 5 entra onde a pessoa ainda vai passar; o 60 e o 6, onde ela já passou. */
    @Test
    void lancamentoNovoEntreAsPaginasNaoRepeteNemPulaNada() throws Exception {
        String primeira = extrato(PERIODO + ", \"limite\": 2");
        lancamento(5, "2026-03-11");
        lancamento(60, "2026-03-11");
        lancamento(6, "2026-03-12");
        String segunda = extrato(", \"limite\": 2" + continua(primeira));
        String terceira = extrato(continua(segunda));

        assertThat(descricoes(primeira)).containsExactly("4", "50");
        assertThat(descricoes(segunda)).containsExactly("5", "3");
        assertThat(descricoes(terceira)).containsExactly("1", "100", "10", "9", "2", "200");
        assertThat(terceira).contains("\"haMais\":false").doesNotContain("codigoContinuacao");
    }

    /** O limite não faz parte do código: sem ele, a página volta ao padrão de 20. */
    @Test
    void semPeriodoAsPaginasSeguintesUsamODaPrimeiraMesmoQueODiaVire() throws Exception {
        lancamento(300, "2026-02-11");
        lancamento(301, "2026-02-10");
        String primeira = extrato(", \"limite\": 1");
        doReturn(Instant.parse("2026-03-14T03:00:00Z")).when(relogio).instant();
        String segunda = extrato(continua(primeira));

        confereDias(primeira, "2026-02-11", "2026-03-12");
        confereDias(segunda, "2026-02-11", "2026-03-12");
        assertThat(descricoes(segunda)).containsExactly("50", "3", "1", "100", "10", "9", "2", "200", "300");
    }

    @ParameterizedTest
    @ValueSource(strings = {PERIODO, ", \"dataInicial\": \"2026-03-09\"", ", \"dataFinal\": \"2026-03-12\"",
        ", \"dataInicial\": null, \"dataFinal\": null"})
    void repetirOMesmoPeriodoJuntoComOCodigoNaoMudaNada(String periodo) throws Exception {
        String primeira = extrato(PERIODO + ", \"limite\": 7");

        String segunda = extrato(periodo + continua(primeira));

        confereDias(segunda, "2026-03-09", "2026-03-12");
        assertThat(descricoes(segunda)).containsExactly("2", "200");
    }

    @Test
    void codigoNuloEOMesmoQueNaoMandarEOUltimoDiaDoCalendarioFunciona() throws Exception {
        String extrato = extrato(", \"dataInicial\": \"2026-03-12\", \"dataFinal\": \"9999-12-31\","
                + " \"codigoContinuacao\": null");

        assertThat(descricoes(extrato)).containsExactly("4");
    }

    /** A outra conta de Ana, a de Bia e uma que não existe: a recusa não conta qual é qual. */
    @Test
    void codigoComOutraContaERecusadoSemDizerSeElaExiste() throws Exception {
        String continua = continua(extrato(PERIODO + ", \"limite\": 2"));

        for (String numero : List.of("1002-2", "2001-1", "9999-9")) {
            confereErro(chama(token("ana", "extrato:ler"), numero, continua), RECUSADO);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {", \"dataInicial\": \"2026-03-10\"", ", \"dataFinal\": \"2026-03-11\"",
        ", \"dataInicial\": \"2026-03-08\", \"dataFinal\": \"2026-03-12\"",
        ", \"dataInicial\": \"2026-03-09\", \"dataFinal\": \"2026-03-13\"",
        ", \"dataInicial\": \"2026-03-12\", \"dataFinal\": \"2026-03-09\""})
    void codigoComOutroPeriodoERecusado(String periodo) throws Exception {
        String continua = continua(extrato(PERIODO + ", \"limite\": 2"));

        confereErro(chama(token("ana", "extrato:ler"), "1001-1", periodo + continua), RECUSADO);
    }

    @Test
    void codigoDeAnaNaoServeParaBia() throws Exception {
        String continua = continua(extrato(PERIODO + ", \"limite\": 2"));
        String bia = token("bia", "extrato:ler");

        for (String numero : List.of("1001-1", "2001-1", "9999-9")) {
            confereErro(chama(bia, numero, continua), RECUSADO);
        }
    }

    @Test
    void codigoComQualquerCaractereTrocadoERecusado() throws Exception {
        String ana = token("ana", "extrato:ler");
        String codigo = codigo(extrato(PERIODO + ", \"limite\": 2"));

        for (int i = 0; i < codigo.length(); i++) {
            char outro = codigo.charAt(i) == 'A' ? 'B' : 'A';
            String adulterado = codigo.substring(0, i) + outro + codigo.substring(i + 1);
            confereErro(chama(ana, "1001-1", ", \"codigoContinuacao\": \"" + adulterado + "\""), RECUSADO);
        }
        // O último caractere tem bits que o Base64 ignora: a troca aqui não muda os bytes, só o texto.
        String mesmosBytes = codigo.substring(0, codigo.length() - 1) + (char) (codigo.charAt(codigo.length() - 1) + 1);
        for (String adulterado : List.of(mesmosBytes, codigo + "A", codigo + "=", codigo + "\\n", " " + codigo,
                codigo.substring(1), codigo.substring(0, codigo.length() - 1), codigo + codigo)) {
            confereErro(chama(ana, "1001-1", ", \"codigoContinuacao\": \"" + adulterado + "\""), RECUSADO);
        }
    }

    /** O limite da página anterior não vale para a seguinte, e o teto de 50 vale em todas. */
    @ParameterizedTest
    @CsvSource({"'', 20", "', \"limite\": null', 20", "', \"limite\": 3', 3", "', \"limite\": 51', 50"})
    void cadaPaginaUsaOLimiteDoProprioPedido(String limite, int quantos) throws Exception {
        for (int id = 1001; id <= 1060; id++) {
            lancamento(id, "2026-03-12");
        }
        String primeira = extrato(PERIODO + ", \"limite\": 2");

        String segunda = extrato(limite + continua(primeira));

        assertThat(descricoes(primeira)).containsExactly("1060", "1059");
        assertThat(descricoes(segunda)).hasSize(quantos).startsWith("1058", "1057", "1056");
        assertThat(JsonPath.<Boolean>read(segunda, "$.haMais")).isTrue();
    }

    /** O dia vira a cada página, e o que é gravado no dia novo fica fora do período da primeira. */
    @Test
    void soComADataInicialOFimContinuaSendoODaPrimeiraPaginaACadaVirada() throws Exception {
        String inicio = ", \"dataInicial\": \"2026-03-11\"";
        String primeira = extrato(inicio + ", \"limite\": 2");
        doReturn(Instant.parse("2026-03-13T03:00:00Z")).when(relogio).instant();
        lancamento(400, "2026-03-13");
        String segunda = extrato(inicio + ", \"limite\": 1" + continua(primeira));
        doReturn(Instant.parse("2026-04-20T03:00:00Z")).when(relogio).instant();
        String terceira = extrato(continua(segunda));

        assertThat(descricoes(primeira)).containsExactly("4", "50");
        assertThat(descricoes(segunda)).containsExactly("3");
        assertThat(descricoes(terceira)).containsExactly("1");
        confereDias(terceira, "2026-03-11", "2026-03-12");
        // Hoje já não é o último dia do período: mandar a data nova junto com o código é pedir outro período.
        confereErro(chama(token("ana", "extrato:ler"), "1001-1",
                ", \"dataFinal\": \"2026-03-13\"" + continua(segunda)), RECUSADO);
    }

    @Test
    void asDatasExtremasDoCalendarioAtravessamAsPaginas() throws Exception {
        lancamento(500, "9999-12-31");
        lancamento(501, "9999-12-31");
        lancamento(502, "0001-01-01");
        lancamento(503, "0001-01-01");
        lancamento(504, "1969-12-31");
        lancamento(505, "1970-01-01");
        String periodo = ", \"dataInicial\": \"0001-01-01\", \"dataFinal\": \"9999-12-31\"";
        List<String> vistos = new ArrayList<>();

        String pagina = extrato(periodo + ", \"limite\": 1");
        vistos.addAll(descricoes(pagina));
        while (JsonPath.<Boolean>read(pagina, "$.haMais")) {
            pagina = extrato(periodo + ", \"limite\": 1" + continua(pagina));
            vistos.addAll(descricoes(pagina));
            assertThat(vistos).as("lançamentos repetidos").doesNotHaveDuplicates();
        }

        assertThat(vistos).containsExactly("501", "500", "4", "50", "3", "1", "100", "10", "9", "2", "200", "505",
                "504", "503", "502");
        confereDias(pagina, "0001-01-01", "9999-12-31");
    }

    /** Cada metade é de um código verdadeiro da mesma pessoa e conta. */
    @Test
    void codigoEmendadoDeDoisCodigosValidosERecusado() throws Exception {
        String umaPagina = codigo(extrato(PERIODO + ", \"limite\": 2"));
        String outroPeriodo = codigo(extrato(", \"dataInicial\": \"2026-03-10\", \"limite\": 2"));

        for (int corte : List.of(11, 22, 32, 43, 60)) {
            confereErro(chama(token("ana", "extrato:ler"), "1001-1", ", \"codigoContinuacao\": \""
                    + umaPagina.substring(0, corte) + outroPeriodo.substring(corte) + "\""), RECUSADO);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"\"", "\" \"", "\"segredo\"", "\"2\"", "2", "0", "true", "{\"segredo\": 1}",
        "[\"segredo\"]", "\"çççç\"", "\"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA\"",
        "\"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA\"",
        "\"__________________________________________________________________________________----\""})
    void codigoMalformadoERecusado(String codigo) throws Exception {
        confereErro(chama(token("ana", "extrato:ler"), "1001-1", ", \"codigoContinuacao\": " + codigo), RECUSADO);
    }

    @Test
    void semAPermissaoNaoContinuaNemConfereOCodigo() throws Exception {
        String continua = continua(extrato(PERIODO + ", \"limite\": 2"));

        for (String resto : List.of(continua, ", \"codigoContinuacao\": \"segredo\"")) {
            confereErro(chama(token("ana", "contas:ler"), "1001-1", resto),
                    "Acesso recusado.\nO token não tem a permissão extrato:ler.");
        }
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void oLogNaoTemOCodigo(CapturedOutput log) throws Exception {
        String codigo = codigo(extrato(PERIODO + ", \"limite\": 2"));
        String continua = ", \"codigoContinuacao\": \"" + codigo + "\"";

        extrato(continua);
        confereErro(chama(token("ana", "extrato:ler"), "1002-2", continua), RECUSADO);

        assertThat(log.getAll()).doesNotContain(codigo, "1001-1", "1002-2", "98765");
    }

    private static String continua(String pagina) {
        return ", \"codigoContinuacao\": \"" + codigo(pagina) + "\"";
    }

    private static String codigo(String pagina) {
        // Como mapa, para um código ausente falhar como nulo.
        String codigo = (String) JsonPath.<Map<String, Object>>read(pagina, "$").get("codigoContinuacao");
        assertThat(codigo).as("codigoContinuacao").isNotNull();
        return codigo;
    }

    private void lancamento(long id, String data) {
        banco.update("INSERT INTO lancamento (id, conta_numero, data, descricao, valor_centavos, direcao)"
                + " VALUES (?, '1001-1', ?, ?, 98765, 'saída')", id, LocalDate.parse(data), String.valueOf(id));
    }

    private String extrato(String resto) throws Exception {
        String corpo = chama(token("ana", "extrato:ler"), "1001-1", resto);
        assertThat(JsonPath.<Boolean>read(corpo, "$.result.isError")).as(corpo).isFalse();
        return texto(corpo);
    }

    private String chama(String token, String numero, String resto) throws Exception {
        return mvc.perform(com(token, verExtrato("{\"numero\": \"" + numero + "\"" + resto + "}")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
