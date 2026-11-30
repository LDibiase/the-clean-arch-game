package com.cleanarchgame.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SesionTest {

    private static final Instant AHORA = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void la_sesion_de_jugador_vence_a_los_30_dias_exactos() {
        UUID id = UUID.randomUUID();
        Sesion sesion = Sesion.deJugador("hash", id, AHORA);
        Instant vence = AHORA.plus(Duration.ofDays(30));

        assertThat(sesion.venceEn()).isEqualTo(vence);
        assertThat(sesion.jugadorId()).isEqualTo(id);
        assertThat(sesion.esAdmin()).isFalse();
        assertThat(sesion.vencida(vence)).isTrue();
        assertThat(sesion.vencida(vence.minusSeconds(1))).isFalse();
    }

    @Test
    void la_sesion_de_admin_vence_a_las_12_horas_y_no_tiene_jugador() {
        Sesion sesion = Sesion.deAdmin("hash", AHORA);
        Instant vence = AHORA.plus(Duration.ofHours(12));

        assertThat(sesion.venceEn()).isEqualTo(vence);
        assertThat(sesion.jugadorId()).isNull();
        assertThat(sesion.esAdmin()).isTrue();
        assertThat(sesion.vencida(vence)).isTrue();
        assertThat(sesion.vencida(vence.minusSeconds(1))).isFalse();
    }
}
