package com.cleanarchgame.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CuentaTest {

    private static final Instant AHORA = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void rechaza_un_apodo_de_21_caracteres() {
        assertThatThrownBy(() -> Cuenta.nueva(UUID.randomUUID(), "a".repeat(21), "hash", AHORA))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("El apodo debe tener entre 1 y 20 caracteres");
    }

    @Test
    void recorta_el_apodo_y_lo_normaliza_para_comparar() {
        Cuenta cuenta = Cuenta.nueva(UUID.randomUUID(), "  Lucas ", "hash", AHORA);

        assertThat(cuenta.apodo()).isEqualTo("Lucas");
        assertThat(cuenta.apodoNormalizado()).isEqualTo("lucas");
    }

    @Test
    void conContrasena_cambia_solo_el_hash() {
        UUID id = UUID.randomUUID();
        Cuenta cuenta = Cuenta.nueva(id, "Lucas", "viejo", AHORA);

        Cuenta nueva = cuenta.conContrasena("nuevo");

        assertThat(nueva.hashDeContrasena()).isEqualTo("nuevo");
        assertThat(nueva).isEqualTo(new Cuenta(id, "Lucas", "nuevo", AHORA));
    }

    @Test
    void contrasena_de_7_o_65_caracteres_es_invalida() {
        assertThatThrownBy(() -> Contrasena.validar("a".repeat(7))).isInstanceOf(DatoInvalidoException.class)
                .hasMessage("La contraseña debe tener entre 8 y 64 caracteres");
        assertThatThrownBy(() -> Contrasena.validar("a".repeat(65))).isInstanceOf(DatoInvalidoException.class);
    }

    @Test
    void contrasena_nula_es_invalida() {
        assertThatThrownBy(() -> Contrasena.validar(null)).isInstanceOf(DatoInvalidoException.class);
    }

    @Test
    void contrasena_de_8_o_64_caracteres_es_valida_y_no_se_recorta() {
        assertThatCode(() -> Contrasena.validar("a".repeat(8))).doesNotThrowAnyException();
        assertThatCode(() -> Contrasena.validar("a".repeat(64))).doesNotThrowAnyException();
        assertThatCode(() -> Contrasena.validar("        ")).doesNotThrowAnyException();
    }
}
