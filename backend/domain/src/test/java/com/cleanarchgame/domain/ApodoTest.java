package com.cleanarchgame.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ApodoTest {

    private static final String MENSAJE = "El apodo debe tener entre 1 y 20 caracteres";
    private static final String CARACTERES_NO_VALIDOS = "El apodo tiene caracteres que no se pueden usar";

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

    @Test
    void letras_con_tilde_numeros_simbolos_y_espacios_comunes_pasan() {
        for (String apodo : List.of("Mar Dev", "Ñandú", "José_99", "Ana 🐉")) {
            assertThat(Apodo.validar(apodo)).as("apodo %s", apodo).isEqualTo(apodo);
        }
    }

    @Test
    void un_caracter_invisible_o_un_espacio_que_no_es_el_comun_se_rechaza() {
        // Con estos, un apodo se ve igual que otro (o no se ve) y el admin podría reiniciar la cuenta equivocada.
        List<String> apodos = List.of(
                "Lu\u200Bcas", // espacio de ancho cero
                "Lu\u00A0cas", // espacio que no corta
                "Mar\tDev", // tabulación
                "Lucas\u202E", // cambia el sentido del texto
                "Lu\u2028cas", // separador de línea
                "Lu\u3000cas", // espacio ideográfico
                "Lu\u0000cas", // carácter de control
                "Lu\uE000cas", // de uso privado
                "Lu\uD800cas", // mitad suelta de un par sustituto
                "Lu\u0378cas", // sin asignar
                "\u200B");

        for (String apodo : apodos) {
            assertThatThrownBy(() -> Apodo.validar(apodo)).as("apodo %s", apodo.codePoints().boxed().toList())
                    .isInstanceOf(DatoInvalidoException.class)
                    .hasMessage(CARACTERES_NO_VALIDOS);
        }
    }

    @Test
    void los_bordes_se_recortan_con_strip_y_el_espacio_que_no_corta_no_es_un_borde() {
        // strip() saca los espacios en blanco de Unicode (también la tabulación y el salto de línea)...
        assertThat(Apodo.validar("\t Lucas\u2003\n")).isEqualTo("Lucas");
        assertThat(Apodo.normalizar("\t Lucas\u2003\n")).isEqualTo("lucas");
        // ...pero el espacio que no corta no cuenta como blanco: queda, y el apodo se rechaza.
        for (String apodo : List.of("\u00A0Lucas", "Lucas\u00A0")) {
            assertThatThrownBy(() -> Apodo.validar(apodo)).isInstanceOf(DatoInvalidoException.class)
                    .hasMessage(CARACTERES_NO_VALIDOS);
        }
    }
}
