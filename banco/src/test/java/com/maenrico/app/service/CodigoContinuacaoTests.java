package com.maenrico.app.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.maenrico.app.model.CodigoContinuacaoRecusadoException;
import com.maenrico.app.model.PosicaoExtrato;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Reiniciar o servidor não cabe num teste pela rota: cada objeto aqui é um início. */
class CodigoContinuacaoTests {

    @Test
    void codigoDeAntesDeReiniciarERecusado() throws Exception {
        UUID pessoa = UUID.fromString("11111111-1111-4111-8111-111111111111");
        PosicaoExtrato posicao = new PosicaoExtrato(LocalDate.parse("2026-03-09"), LocalDate.parse("2026-03-12"),
                LocalDate.parse("2026-03-11"), 50);
        CodigoContinuacao antes = new CodigoContinuacao();
        CodigoContinuacao depois = new CodigoContinuacao();
        String codigo = antes.gera(pessoa, "1001-1", posicao);

        assertThat(antes.le(pessoa, "1001-1", codigo)).isEqualTo(posicao);
        assertThatThrownBy(() -> depois.le(pessoa, "1001-1", codigo))
                .isInstanceOf(CodigoContinuacaoRecusadoException.class);
    }
}
