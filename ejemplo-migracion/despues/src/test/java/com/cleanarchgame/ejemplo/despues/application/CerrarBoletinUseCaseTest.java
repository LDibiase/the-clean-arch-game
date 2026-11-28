package com.cleanarchgame.ejemplo.despues.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cleanarchgame.ejemplo.despues.application.CerrarBoletinUseCase.BoletinCerrado;
import com.cleanarchgame.ejemplo.despues.application.CerrarBoletinUseCase.Pedido;
import com.cleanarchgame.ejemplo.despues.application.CerrarBoletinUseCase.PromedioDeMateria;
import com.cleanarchgame.ejemplo.despues.domain.Alumno;
import com.cleanarchgame.ejemplo.despues.domain.Boletin;
import com.cleanarchgame.ejemplo.despues.domain.Condicion;
import com.cleanarchgame.ejemplo.despues.domain.FaltanNotasException;
import com.cleanarchgame.ejemplo.despues.domain.Materia;
import com.cleanarchgame.ejemplo.despues.domain.Nota;
import com.cleanarchgame.ejemplo.despues.domain.Periodo;
import com.cleanarchgame.ejemplo.despues.domain.PeriodoInvalidoException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** El caso de uso con un puerto en memoria y un reloj fijo: sin Spring, sin base, en milisegundos. */
class CerrarBoletinUseCaseTest {

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-28T12:00:00Z"), ZoneOffset.UTC);
    private static final Alumno SOFIA = new Alumno(1, "Sofía Gómez");
    private static final Materia MATEMATICA = new Materia(1, "Matemática");
    private static final Materia LENGUA = new Materia(2, "Lengua");

    private final BoletinesEnMemoria boletines = new BoletinesEnMemoria();
    private final CerrarBoletinUseCase cerrarBoletin = new CerrarBoletinUseCase(boletines, RELOJ);

    @Test
    void cierra_guarda_y_devuelve_lo_que_quedo_en_cada_materia() {
        boletines.agregar(boletinDeSofia(List.of(nota("7"), nota("8"), nota("6")), List.of(nota("4"), nota("5"))));

        BoletinCerrado cerrado = cerrarBoletin.ejecutar(new Pedido(1, 1));

        assertThat(cerrado).isEqualTo(new BoletinCerrado("Sofía Gómez", 1, LocalDate.of(2026, 11, 28), List.of(
                new PromedioDeMateria("Matemática", new BigDecimal("7.00"), Condicion.APROBADA),
                new PromedioDeMateria("Lengua", new BigDecimal("4.50"), Condicion.DESAPROBADA))));
        assertThat(boletines.guardados()).singleElement().satisfies(guardado ->
                assertThat(guardado.fechaCierre()).contains(LocalDate.of(2026, 11, 28)));
    }

    @Test
    void si_el_boletin_no_se_puede_cerrar_no_guarda_nada() {
        boletines.agregar(boletinDeSofia(List.of(nota("7")), List.of()));

        assertThatThrownBy(() -> cerrarBoletin.ejecutar(new Pedido(1, 1))).isInstanceOf(FaltanNotasException.class);
        assertThat(boletines.guardados()).isEmpty();
    }

    @Test
    void alumno_inexistente() {
        assertThatThrownBy(() -> cerrarBoletin.ejecutar(new Pedido(99, 1)))
                .isInstanceOf(AlumnoInexistenteException.class)
                .hasMessage("No existe el alumno 99");
    }

    @Test
    void el_periodo_se_revisa_antes_de_buscar_al_alumno() {
        assertThatThrownBy(() -> cerrarBoletin.ejecutar(new Pedido(99, 4)))
                .isInstanceOf(PeriodoInvalidoException.class);
    }

    private static Boletin boletinDeSofia(List<Nota> deMatematica, List<Nota> deLengua) {
        Map<Materia, List<Nota>> notas = new LinkedHashMap<>();
        notas.put(MATEMATICA, deMatematica);
        notas.put(LENGUA, deLengua);
        return new Boletin(SOFIA, new Periodo(1), notas, null);
    }

    private static Nota nota(String valor) {
        return new Nota(new BigDecimal(valor));
    }
}
