package com.cleanarchgame.ejemplo.despues.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class NotaTest {

    @Test
    void va_de_1_a_10() {
        assertThat(new Nota(new BigDecimal("1")).valor()).isEqualTo(new BigDecimal("1"));
        assertThat(new Nota(new BigDecimal("10")).valor()).isEqualTo(new BigDecimal("10"));
    }

    @Test
    void no_hay_notas_fuera_de_1_a_10() {
        assertThatThrownBy(() -> new Nota(new BigDecimal("0.99"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Nota(new BigDecimal("10.01"))).isInstanceOf(IllegalArgumentException.class);
    }
}
