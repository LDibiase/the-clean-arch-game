package com.cleanarchgame.ejemplo.despues.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PeriodoTest {

    @Test
    void hay_tres_trimestres() {
        assertThat(new Periodo(1).numero()).isEqualTo(1);
        assertThat(new Periodo(3).numero()).isEqualTo(3);
    }

    @Test
    void no_hay_periodo_0_ni_4() {
        assertThatThrownBy(() -> new Periodo(0))
                .isInstanceOf(PeriodoInvalidoException.class)
                .hasMessage("El período tiene que ser 1, 2 o 3");
        assertThatThrownBy(() -> new Periodo(4)).isInstanceOf(PeriodoInvalidoException.class);
    }
}
