package com.maenrico.app.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.maenrico.app.AppApplication;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** Sobe a aplicação inteira num schema só deste teste, que começa sem nenhuma tabela. */
class InicioTests {

    private final JdbcTemplate banco = new JdbcTemplate(new DriverManagerDataSource(
            System.getenv("SPRING_DATASOURCE_URL"), System.getenv("SPRING_DATASOURCE_USERNAME"), ""));

    @BeforeEach
    @AfterEach
    void apagaOSchema() {
        banco.execute("DROP SCHEMA IF EXISTS inicio CASCADE");
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://localhost:8080", "http://localhost:18080"})
    void emLocalhostCarregaAsContasEReiniciarNaoAsDuplica(String endereco) {
        sobe(endereco).close();
        sobe(endereco).close();

        assertThat(banco.queryForList("SELECT numero FROM inicio.conta ORDER BY numero", String.class))
                .containsExactly("1001-1", "1002-2", "2001-1");
        assertThat(linhas("pessoa")).isEqualTo(2);
        assertThat(banco.queryForList("SELECT saldo_centavos FROM inicio.conta ORDER BY numero", Long.class))
                .containsExactly(123_456L, 500_007L, 98_765L);
    }

    @Test
    void bancoCriadoAntesDoSaldoGanhaOsSaldosFicticios() {
        Flyway.configure().dataSource(banco.getDataSource()).schemas("inicio").target("1").load().migrate();
        banco.update("INSERT INTO inicio.pessoa (id) VALUES ('11111111-1111-4111-8111-111111111111')");
        banco.update("INSERT INTO inicio.conta (numero, pessoa_id, tipo)"
                + " VALUES ('1001-1', '11111111-1111-4111-8111-111111111111', 'corrente')");

        sobe("http://localhost:8080").close();

        assertThat(banco.queryForObject("SELECT saldo_centavos FROM inicio.conta WHERE numero = '1001-1'", Long.class))
                .isEqualTo(123_456L);
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://banco.exemplo.test", "https://localhost.exemplo.test",
        "https://banco.exemplo.test/localhost", "https://localhost@banco.exemplo.test",
        "https://banco.exemplo.test?host=localhost", "http://127.0.0.1:8080"})
    void emOutroEnderecoNaoCriaPessoaNemConta(String endereco) {
        sobe(endereco).close();

        assertThat(linhas("pessoa")).isZero();
        assertThat(linhas("conta")).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "http://", "http://localhost:8080/", "localhost:8080", "ftp://localhost:8080"})
    void semEnderecoValidoNaoSobeEDizOQueFalta(String endereco) {
        assertThatThrownBy(() -> sobe(endereco).close()).hasStackTraceContaining("defina URL_BANCO");
    }

    private Integer linhas(String tabela) {
        return banco.queryForObject("SELECT count(*) FROM inicio." + tabela, Integer.class);
    }

    private static ConfigurableApplicationContext sobe(String endereco) {
        return SpringApplication.run(AppApplication.class, "--server.port=0", "--URL_BANCO=" + endereco,
                "--spring.datasource.url=" + System.getenv("SPRING_DATASOURCE_URL") + "?currentSchema=inicio",
                "--spring.flyway.default-schema=inicio");
    }
}
