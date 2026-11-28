package com.cleanarchgame.ejemplo.despues.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Las reglas del cierre, en Java puro: ni Spring, ni base, ni HTTP. */
class BoletinTest {

    private static final Alumno SOFIA = new Alumno(1, "Sofía Gómez");
    private static final Periodo PRIMERO = new Periodo(1);
    private static final Materia MATEMATICA = new Materia(1, "Matemática");
    private static final Materia LENGUA = new Materia(2, "Lengua");
    private static final LocalDate HOY = LocalDate.of(2026, 11, 28);

    @Test
    void al_cerrar_queda_la_fecha_y_el_promedio_de_cada_materia() {
        Boletin boletin = abierto(notas("7", "8", "6"), notas("4", "5"));

        boletin.cerrar(HOY);

        assertThat(boletin.fechaCierre()).contains(HOY);
        assertThat(boletin.promedios()).containsOnlyKeys(MATEMATICA, LENGUA);
        assertThat(boletin.promedios().values()).extracting(Promedio::valor)
                .containsExactly(new BigDecimal("7.00"), new BigDecimal("4.50"));
    }

    @Test
    void no_se_cierra_dos_veces() {
        Boletin boletin = abierto(notas("7"), notas("4"));
        boletin.cerrar(HOY);

        assertThatThrownBy(() -> boletin.cerrar(HOY.plusDays(1)))
                .isInstanceOf(BoletinYaCerradoException.class)
                .hasMessage("El boletín del período 1 ya está cerrado");
        assertThat(boletin.fechaCierre()).contains(HOY);
    }

    @Test
    void un_boletin_que_ya_estaba_cerrado_tampoco_se_cierra() {
        Boletin boletin = new Boletin(SOFIA, PRIMERO, conNotas(notas("7"), notas("4")), HOY.minusDays(30));

        assertThatThrownBy(() -> boletin.cerrar(HOY)).isInstanceOf(BoletinYaCerradoException.class);
    }

    @Test
    void no_se_cierra_si_una_materia_no_tiene_notas() {
        Boletin boletin = abierto(notas("8"), notas());

        assertThatThrownBy(() -> boletin.cerrar(HOY))
                .isInstanceOf(FaltanNotasException.class)
                .hasMessage("Lengua no tiene notas en el período 1");
        assertThat(boletin.estaCerrado()).isFalse();
    }

    /** Un boletín abierto con Matemática y Lengua, en ese orden. */
    private static Boletin abierto(List<Nota> deMatematica, List<Nota> deLengua) {
        return new Boletin(SOFIA, PRIMERO, conNotas(deMatematica, deLengua), null);
    }

    private static Map<Materia, List<Nota>> conNotas(List<Nota> deMatematica, List<Nota> deLengua) {
        Map<Materia, List<Nota>> notas = new LinkedHashMap<>();
        notas.put(MATEMATICA, deMatematica);
        notas.put(LENGUA, deLengua);
        return notas;
    }

    static List<Nota> notas(String... valores) {
        return Arrays.stream(valores).map(valor -> new Nota(new BigDecimal(valor))).toList();
    }
}
