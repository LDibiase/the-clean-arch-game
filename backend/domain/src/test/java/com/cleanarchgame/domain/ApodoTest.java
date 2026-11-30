package com.cleanarchgame.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ApodoTest {

    private static final String MENSAJE = "El apodo debe tener entre 1 y 20 caracteres";

    @Test
    void recorta_los_bordes() {
        assertThat(Apodo.validar("  Lucas ")).isEqualTo("Lucas");
    }

    @Test
    void veinte_caracteres_comunes_pasan() {
        assertThat(Apodo.validar("a".repeat(20))).isEqualTo("a".repeat(20));
        assertThat(Apodo.validar("Ñandú-Ágil-Ñandú-Úlo")).isEqualTo("Ñandú-Ágil-Ñandú-Úlo");
    }

    @Test
    void un_apodo_que_al_normalizarse_pasa_de_20_caracteres_se_rechaza() {
        // La İ (I con punto) en minúscula son dos caracteres: veinte de ellas se guardarían como cuarenta.
        String apodo = "İ".repeat(20);
        assertThat(Apodo.normalizar(apodo)).hasSize(40);

        assertThatThrownBy(() -> Apodo.validar(apodo)).isInstanceOf(DatoInvalidoException.class).hasMessage(MENSAJE);
        assertThatThrownBy(() -> Apodo.validar("a".repeat(19) + "İ")).isInstanceOf(DatoInvalidoException.class)
                .hasMessage(MENSAJE);
        // Con lugar para el carácter de más, sí entra.
        assertThat(Apodo.validar("a".repeat(18) + "İ")).isEqualTo("a".repeat(18) + "İ");
    }

    @Test
    void la_cuenta_y_la_partida_tambien_lo_rechazan() {
        String apodo = "İ".repeat(20);

        assertThatThrownBy(() -> Cuenta.nueva(UUID.randomUUID(), apodo, "hash", Instant.EPOCH))
                .isInstanceOf(DatoInvalidoException.class).hasMessage(MENSAJE);
        assertThatThrownBy(() -> Partida.nueva(UUID.randomUUID(), apodo))
                .isInstanceOf(DatoInvalidoException.class).hasMessage(MENSAJE);
    }

    @Test
    void vacio_o_de_21_caracteres_se_rechaza() {
        assertThatThrownBy(() -> Apodo.validar("   ")).isInstanceOf(DatoInvalidoException.class).hasMessage(MENSAJE);
        assertThatThrownBy(() -> Apodo.validar("a".repeat(21))).isInstanceOf(DatoInvalidoException.class)
                .hasMessage(MENSAJE);
    }
}
