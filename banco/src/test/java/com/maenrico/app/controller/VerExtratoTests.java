package com.maenrico.app.controller;

import static com.maenrico.app.controller.ChamadaMcp.com;
import static com.maenrico.app.controller.ChamadaMcp.listarFerramentas;
import static com.maenrico.app.controller.ChamadaMcp.verExtrato;
import static com.maenrico.app.controller.KeycloakDeTeste.token;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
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

/** Os lançamentos são deste teste: os fictícios mudam de data a cada dia. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class VerExtratoTests {

    static final String PERIODO_INVALIDO = "Período inválido.\nA dataInicial não pode ser depois da dataFinal, que é "
            + "hoje quando não informada. Troque uma das duas.";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate banco;

    /** O fuso continua o configurado: os testes só trocam o instante. */
    @MockitoSpyBean
    Clock relogio;

    @BeforeEach
    void tiraOsLancamentosFicticios() {
        banco.update("DELETE FROM lancamento");
    }

    @Test
    void periodoDevolveOsLancamentosDoMaisRecenteAoMaisAntigoComOsDoisDiasInteiros() throws Exception {
        lancamento(1, "1001-1", "2026-03-09", "Véspera", 100, "saída");
        lancamento(2, "1001-1", "2026-03-10", "Padaria", 5, "saída");
        lancamento(4, "1001-1", "2026-03-12", "Salário", 9_007_199_254_740_993L, "entrada");
        lancamento(3, "1001-1", "2026-03-12", "Mercado", 12_340, "saída");
        lancamento(5, "1001-1", "2026-03-13", "Dia seguinte", 100, "saída");
        lancamento(6, "1002-2", "2026-03-11", "Outra conta", 100, "saída");

        assertThat(extrato("{\"numero\": \"1001-1\", \"dataInicial\": \"2026-03-10\", \"dataFinal\": \"2026-03-12\"}"))
                .isEqualTo("{\"numero\":\"1001-1\",\"dataInicial\":\"2026-03-10\",\"dataFinal\":\"2026-03-12\","
                        + "\"moeda\":\"BRL\",\"lancamentos\":["
                        + "{\"data\":\"2026-03-12\",\"descricao\":\"Salário\",\"valor\":\"90071992547409.93\","
                        + "\"direcao\":\"entrada\"},"
                        + "{\"data\":\"2026-03-12\",\"descricao\":\"Mercado\",\"valor\":\"123.40\",\"direcao\":\"saída\"},"
                        + "{\"data\":\"2026-03-10\",\"descricao\":\"Padaria\",\"valor\":\"0.05\",\"direcao\":\"saída\"}],"
                        + "\"haMais\":false}");
    }

    /** Às 2h de 11/03 em UTC ainda são 23h de 10/03 em São Paulo; às 3h, o dia já virou nos dois. */
    @ParameterizedTest
    @CsvSource({"2026-03-11T02:59:59Z, 2026-02-09, 2026-03-10", "2026-03-11T03:00:00Z, 2026-02-10, 2026-03-11"})
    void semPeriodoConsultaTrintaDiasContandoHojeNoFusoConfigurado(String agora, String inicio, String fim)
            throws Exception {
        agora(agora);
        LocalDate primeiro = LocalDate.parse(inicio);
        LocalDate ultimo = LocalDate.parse(fim);
        lancamento(1, "1001-1", primeiro.minusDays(1).toString(), "Antes", 100, "saída");
        lancamento(2, "1001-1", inicio, "Primeiro dia", 100, "saída");
        lancamento(3, "1001-1", fim, "Hoje", 100, "saída");
        lancamento(4, "1001-1", ultimo.plusDays(1).toString(), "Amanhã", 100, "saída");

        for (String argumentos : List.of("{\"numero\": \"1001-1\"}",
                "{\"numero\": \"1001-1\", \"dataInicial\": null, \"dataFinal\": null, \"limite\": null}")) {
            String extrato = extrato(argumentos);
            confereDias(extrato, inicio, fim);
            assertThat(descricoes(extrato)).containsExactly("Hoje", "Primeiro dia");
        }
    }

    @Test
    void soComUmaDasDatasCompletaAOutra() throws Exception {
        agora("2026-03-11T02:00:00Z");

        confereDias(extrato("{\"numero\": \"1001-1\", \"dataInicial\": \"2025-01-01\"}"), "2025-01-01", "2026-03-10");
        confereDias(extrato("{\"numero\": \"1001-1\", \"dataInicial\": \"2026-03-10\"}"), "2026-03-10", "2026-03-10");
        confereDias(extrato("{\"numero\": \"1001-1\", \"dataFinal\": \"2025-01-31\"}"), "2025-01-02", "2025-01-31");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"dataInicial\": \"2026-03-11\", \"dataFinal\": \"2026-03-10\"",
        "\"dataInicial\": \"2026-03-11\""})
    void dataInicialPosteriorAFinalERecusada(String periodo) throws Exception {
        agora("2026-03-11T02:00:00Z");

        confereErro(chama("ana", "extrato:ler", "{\"numero\": \"1001-1\", " + periodo + "}"), PERIODO_INVALIDO);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"\"", "\" \"", "\"segredo\"", "\"10/03/2026\"", "\"2026-3-1\"", "\"2026-02-30\"",
        "\"2026-13-01\"", "\"2026-03-10T00:00:00Z\"", "\"2026-03-10\\n\"", "\"+12026-03-10\"", "20260310", "true",
        "{\"segredo\": 1}", "[\"2026-03-10\"]"})
    void dataEmFormatoErradoDizOCampoEOFormato(String data) throws Exception {
        for (String campo : List.of("dataInicial", "dataFinal")) {
            confereErro(chama("ana", "extrato:ler", "{\"numero\": \"1001-1\", \"" + campo + "\": " + data + "}"),
                    "Campo " + campo + " inválido.\nInforme uma data que exista, no formato AAAA-MM-DD, ou deixe o campo "
                            + "de fora. Exemplo: 2026-01-31.");
        }
    }

    @ParameterizedTest
    @CsvSource({"null, 20", "1, 1", "19, 19", "50, 50", "51, 50", "2147483648, 50", "99999999999999999999999, 50"})
    void limiteDizQuantosVemEAvisaQueHaMais(String limite, int quantos) throws Exception {
        for (int id = 1; id <= 51; id++) {
            lancamento(id, "1001-1", "2026-03-10", "Item " + id, 100, "saída");
        }

        String extrato = extrato("{\"numero\": \"1001-1\", \"dataInicial\": \"2026-03-10\","
                + " \"dataFinal\": \"2026-03-10\", \"limite\": " + limite + "}");

        assertThat(descricoes(extrato)).hasSize(quantos).startsWith("Item 51");
        assertThat(JsonPath.<Boolean>read(extrato, "$.haMais")).isTrue();
        assertThat(JsonPath.<String>read(extrato, "$.aviso")).isEqualTo("Há mais lançamentos neste período do que os "
                + "que vieram. Para ver outros, peça um período menor ou um limite maior, até 50.");
    }

    @Test
    void quandoVemTudoNaoAvisa() throws Exception {
        lancamento(1, "1001-1", "2026-03-10", "Item 1", 100, "saída");
        lancamento(2, "1001-1", "2026-03-10", "Item 2", 100, "saída");

        String extrato = extrato("{\"numero\": \"1001-1\", \"dataInicial\": \"2026-03-10\","
                + " \"dataFinal\": \"2026-03-10\", \"limite\": 2}");

        assertThat(descricoes(extrato)).containsExactly("Item 2", "Item 1");
        assertThat(extrato).contains("\"haMais\":false").doesNotContain("aviso");
    }

    /** O total é o do período; os vizinhos, um dia antes e um depois, não podem contar como mais lançamentos. */
    @ParameterizedTest
    @CsvSource({"20, null, 20, false", "21, null, 20, true", "49, 50, 49, false", "50, 50, 50, false",
        "50, 51, 50, false", "50, 99999999999999999999999, 50, false", "51, 50, 50, true", "51, 51, 50, true"})
    void soAvisaQuandoOPeriodoTemMaisDoQueVeio(int total, String limite, int quantos, boolean haMais)
            throws Exception {
        lancamento(1000, "1001-1", "2026-03-09", "Véspera", 100, "saída");
        lancamento(1001, "1001-1", "2026-03-11", "Dia seguinte", 100, "saída");
        for (int id = 1; id <= total; id++) {
            lancamento(id, "1001-1", "2026-03-10", "Item " + id, 100, "saída");
        }

        String extrato = extrato("{\"numero\": \"1001-1\", \"dataInicial\": \"2026-03-10\","
                + " \"dataFinal\": \"2026-03-10\", \"limite\": " + limite + "}");

        assertThat(descricoes(extrato)).hasSize(quantos).doesNotContain("Véspera", "Dia seguinte");
        assertThat(JsonPath.<Boolean>read(extrato, "$.haMais")).isEqualTo(haMais);
        assertThat(extrato.contains("\"aviso\"")).isEqualTo(haMais);
    }

    /** A ordem de gravação e a alfabética são diferentes da esperada, e o corte do limite cai no meio do empate. */
    @Test
    void empateDeDataSegueOIdentificadorComoNumeroMesmoNoCorteDoLimite() throws Exception {
        lancamento(10, "1001-1", "2026-03-10", "Dez", 100, "saída");
        lancamento(9, "1001-1", "2026-03-10", "Nove", 100, "saída");
        lancamento(100, "1001-1", "2026-03-10", "Cem", 100, "entrada");
        lancamento(2, "1001-1", "2026-03-11", "Dois", 100, "saída");
        lancamento(200, "1001-1", "2026-03-09", "Duzentos", 100, "saída");
        String periodo = "{\"numero\": \"1001-1\", \"dataInicial\": \"2026-03-09\", \"dataFinal\": \"2026-03-11\"";

        assertThat(descricoes(extrato(periodo + "}"))).containsExactly("Dois", "Cem", "Dez", "Nove", "Duzentos");
        assertThat(descricoes(extrato(periodo + ", \"limite\": 3}"))).containsExactly("Dois", "Cem", "Dez");
    }

    @Test
    void vinteENoveDeFevereiroSoValeEmAnoBissexto() throws Exception {
        confereDias(extrato("{\"numero\": \"1001-1\", \"dataFinal\": \"2024-02-29\"}"), "2024-01-31", "2024-02-29");
        confereDias(extrato("{\"numero\": \"1001-1\", \"dataFinal\": \"2024-03-01\"}"), "2024-02-01", "2024-03-01");
        confereErro(chama("ana", "extrato:ler", "{\"numero\": \"1001-1\", \"dataFinal\": \"2026-02-29\"}"),
                "Campo dataFinal inválido.\nInforme uma data que exista, no formato AAAA-MM-DD, ou deixe o campo de "
                        + "fora. Exemplo: 2026-01-31.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "-99999999999999999999999", "1.5", "\"dez\"", "\"10\"", "\"\"", "true",
        "{\"segredo\": 1}", "[10]"})
    void limiteQueNaoEInteiroPositivoERecusado(String limite) throws Exception {
        confereErro(chama("ana", "extrato:ler", "{\"numero\": \"1001-1\", \"limite\": " + limite + "}"),
                "Campo limite inválido.\nInforme um número inteiro de 1 a 50, ou deixe o campo de fora para receber "
                        + "até 20.");
    }

    @Test
    void periodoSemLancamentosInformaQueNaoHouve() throws Exception {
        assertThat(extrato("{\"numero\": \"1001-1\", \"dataInicial\": \"2026-03-10\", \"dataFinal\": \"2026-03-10\"}"))
                .isEqualTo("{\"numero\":\"1001-1\",\"dataInicial\":\"2026-03-10\",\"dataFinal\":\"2026-03-10\","
                        + "\"moeda\":\"BRL\",\"lancamentos\":[],\"haMais\":false,"
                        + "\"aviso\":\"Não houve lançamentos neste período.\"}");
    }

    /** O último período não tem lançamento nenhum, nem na conta de Bia. */
    @ParameterizedTest
    @ValueSource(strings = {"", ", \"limite\": 1", ", \"dataInicial\": \"2026-03-10\", \"dataFinal\": \"2026-03-10\"",
        ", \"dataInicial\": \"2026-03-10\", \"limite\": 1",
        ", \"dataInicial\": \"2001-01-01\", \"dataFinal\": \"2001-01-31\", \"limite\": 1"})
    void contaDeOutraPessoaEContaInexistenteTemAMesmaResposta(String resto) throws Exception {
        agora("2026-03-11T02:00:00Z");
        lancamento(1, "2001-1", "2026-03-10", "segredo", 98_765, "saída");
        lancamento(2, "2001-1", "2026-03-10", "segredo", 98_765, "saída");

        String deBia = chama("ana", "extrato:ler", "{\"numero\": \"2001-1\"" + resto + "}");

        confereErro(deBia, "Conta não encontrada.\nNenhuma conta da pessoa autenticada tem esse número.");
        assertThat(chama("ana", "extrato:ler", "{\"numero\": \"9999-9\"" + resto + "}")).isEqualTo(deBia);
    }

    @Test
    void cadaPessoaVeOExtratoDaPropriaContaMesmoQueOPedidoDigaOutra() throws Exception {
        lancamento(1, "2001-1", "2026-03-10", "De Bia", 100, "saída");
        String periodo = "\"dataInicial\": \"2026-03-10\", \"dataFinal\": \"2026-03-10\","
                + " \"pessoaId\": \"22222222-2222-4222-8222-222222222222\"";

        assertThat(descricoes(texto(chama("bia", "extrato:ler", "{\"numero\": \"2001-1\", " + periodo + "}"))))
                .containsExactly("De Bia");
        confereErro(chama("ana", "extrato:ler", "{\"numero\": \"2001-1\", " + periodo + "}"),
                "Conta não encontrada.\nNenhuma conta da pessoa autenticada tem esse número.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "null", "{\"numero\": null}", "{\"numero\": \"\"}", "{\"numero\": 98765}",
        "{\"numero\": \"segredo\"}", "{\"numero\": [\"1001-1\"]}"})
    void numeroInvalidoDizOQueCorrigir(String argumentos) throws Exception {
        confereErro(chama("ana", "extrato:ler", argumentos), VerSaldoTests.NUMERO_INVALIDO);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"numero\": \"1001-1\"}", "{\"numero\": \"2001-1\"}", "{\"numero\": \"9999-9\"}", "{}",
        "{\"numero\": \"1001-1\", \"dataInicial\": \"segredo\"}", "{\"numero\": \"1001-1\", \"limite\": \"dez\"}"})
    void semAPermissaoRecusaAntesDeOlharOPedido(String argumentos) throws Exception {
        for (String permissao : List.of("contas:ler", "profile")) {
            confereErro(chama("ana", permissao, argumentos),
                    "Acesso recusado.\nO token não tem a permissão extrato:ler.");
        }
    }

    @Test
    void ferramentaExplicaDatasPadraoLimiteEHaMaisAoAgente() throws Exception {
        String catalogo = mvc.perform(com(token("ana", "extrato:ler"), listarFerramentas())).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        String ferramenta = "$.result.tools[?(@.name == 'ver_extrato')]";

        assertThat(JsonPath.<List<String>>read(catalogo, ferramenta + ".description").getFirst())
                .contains("AAAA-MM-DD", "30 dias", "20", "50", "haMais", "BRL", "listar_contas")
                .doesNotContainIgnoringCase("continuação");
        Map<String, Object> entrada = JsonPath.<List<Map<String, Object>>>read(catalogo, ferramenta + ".inputSchema")
                .getFirst();
        assertThat(entrada).containsEntry("required", List.of("numero"));
        assertThat(JsonPath.<Map<String, Object>>read(entrada, "$.properties"))
                .containsOnlyKeys("numero", "dataInicial", "dataFinal", "limite");
        assertThat(JsonPath.<String>read(entrada, "$.properties.limite.type")).isEqualTo("integer");
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void oLogNaoTemDadoBancario(CapturedOutput log) throws Exception {
        lancamento(1, "1001-1", "2026-03-10", "Farmácia Sigilosa", 7_654_321, "saída");
        String periodo = ", \"dataInicial\": \"2026-03-10\", \"dataFinal\": \"2026-03-10\"}";

        assertThat(extrato("{\"numero\": \"1001-1\"" + periodo)).contains("Farmácia Sigilosa", "76543.21");
        chama("ana", "extrato:ler", "{\"numero\": \"2001-1\"" + periodo);
        chama("ana", "extrato:ler", "{\"numero\": \"1001-1\", \"limite\": 0}");
        chama("ana", "extrato:ler", "{\"numero\": \"1001-1\", \"dataInicial\": \"9999-01-01\"}");

        assertThat(log.getAll()).doesNotContain("Sigilosa", "76543", "7654321", "1001-1", "2001-1");
    }

    private void agora(String instante) {
        doReturn(Instant.parse(instante)).when(relogio).instant();
    }

    private static void confereDias(String extrato, String inicio, String fim) {
        assertThat(JsonPath.<String>read(extrato, "$.dataInicial")).isEqualTo(inicio);
        assertThat(JsonPath.<String>read(extrato, "$.dataFinal")).isEqualTo(fim);
    }

    private static List<String> descricoes(String extrato) {
        return JsonPath.read(extrato, "$.lancamentos[*].descricao");
    }

    private static void confereErro(String corpo, String mensagem) {
        assertThat(JsonPath.<Boolean>read(corpo, "$.result.isError")).isTrue();
        assertThat(texto(corpo)).isEqualTo(mensagem);
        assertThat(corpo).doesNotContain("segredo", "98765");
    }

    private void lancamento(long id, String conta, String data, String descricao, long centavos, String direcao) {
        banco.update("INSERT INTO lancamento (id, conta_numero, data, descricao, valor_centavos, direcao)"
                + " VALUES (?, ?, ?, ?, ?, ?)", id, conta, LocalDate.parse(data), descricao, centavos, direcao);
    }

    private String extrato(String argumentos) throws Exception {
        return texto(chama("ana", "extrato:ler", argumentos));
    }

    private static String texto(String corpo) {
        return JsonPath.read(corpo, "$.result.content[0].text");
    }

    private String chama(String pessoa, String permissao, String argumentos) throws Exception {
        return mvc.perform(com(token(pessoa, permissao), verExtrato(argumentos))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
