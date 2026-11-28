package com.cleanarchgame.ejemplo.despues.domain;

import static com.cleanarchgame.ejemplo.despues.domain.BoletinTest.notas;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class PromedioTest {

    @Test
    void es_la_media_de_las_notas_con_dos_decimales() {
        assertThat(Promedio.de(notas("7", "8", "6")).valor()).isEqualTo(new BigDecimal("7.00"));
    }

    @Test
    void redondea_a_dos_decimales_con_la_mitad_hacia_arriba() {
        assertThat(Promedio.de(notas("7", "7", "8")).valor()).isEqualTo(new BigDecimal("7.33"));
        assertThat(Promedio.de(notas("6", "7", "7")).valor()).isEqualTo(new BigDecimal("6.67"));
        assertThat(Promedio.de(notas("6", "6", "6", "6.50")).valor()).isEqualTo(new BigDecimal("6.13"));
    }

    @Test
    void aprueba_con_6_justo() {
        assertThat(Promedio.de(notas("5", "7")).condicion()).isEqualTo(Condicion.APROBADA);
    }

    @Test
    void desaprueba_con_5_99() {
        assertThat(Promedio.de(notas("5.98", "6")).condicion()).isEqualTo(Condicion.DESAPROBADA);
    }

    @Test
    void siempre_tiene_dos_decimales() {
        assertThat(new Promedio(new BigDecimal("7.00")).valor()).isEqualTo(new BigDecimal("7.00"));
        assertThatThrownBy(() -> new Promedio(new BigDecimal("7.333"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Promedio(new BigDecimal("7"))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sin_notas_no_hay_promedio() {
        assertThatThrownBy(() -> Promedio.de(List.of())).isInstanceOf(IllegalArgumentException.class);
    }
}
