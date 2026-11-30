package com.cleanarchgame.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.cleanarchgame.domain.Estadisticas.Conteo;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EstadisticasTest {

    private static final UUID JUGADOR = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");

    private static RondaJugada ronda(int calabozo, Efectividad efectividad, EstadoCombate estado, Instant cuando) {
        return new RondaJugada(JUGADOR, 1, calabozo, "e", "s", "h", efectividad, estado, cuando);
    }

    private static RondaJugada ronda(int calabozo, Efectividad efectividad) {
        return ronda(calabozo, efectividad, EstadoCombate.EN_CURSO, T0);
    }

    @Test
    void sin_rondas_todo_es_cero_y_hay_un_conteo_por_calabozo() {
        Estadisticas e = Estadisticas.de(List.of(), 6);

        assertThat(e.total()).isEqualTo(new Conteo(0, 0, 0, 0));
        assertThat(e.total().porcentajeDeCriticos()).isZero();
        assertThat(e.porCalabozo()).hasSize(6).containsOnly(new Conteo(0, 0, 0, 0));
        assertThat(e.combatesPerdidos()).isZero();
        assertThat(e.primeraJugada()).isNull();
        assertThat(e.ultimaJugada()).isNull();
    }

    @Test
    void cuenta_por_efectividad_y_calcula_el_porcentaje_de_criticos() {
        Estadisticas e = Estadisticas.de(List.of(
                ronda(1, Efectividad.CRITICO), ronda(1, Efectividad.CRITICO), ronda(1, Efectividad.CRITICO),
                ronda(1, Efectividad.PARCIAL)), 6);

        assertThat(e.total()).isEqualTo(new Conteo(4, 3, 1, 0));
        assertThat(e.total().porcentajeDeCriticos()).isEqualTo(75);
    }

    @Test
    void el_porcentaje_redondea_half_up() {
        assertThat(new Conteo(3, 1, 2, 0).porcentajeDeCriticos()).isEqualTo(33);
        assertThat(new Conteo(3, 2, 1, 0).porcentajeDeCriticos()).isEqualTo(67);
        assertThat(new Conteo(8, 1, 7, 0).porcentajeDeCriticos()).isEqualTo(13);
    }

    @Test
    void separa_por_calabozo_y_deja_en_cero_los_no_jugados() {
        Estadisticas e = Estadisticas.de(List.of(
                ronda(1, Efectividad.CRITICO), ronda(3, Efectividad.ERROR), ronda(3, Efectividad.PARCIAL)), 4);

        assertThat(e.porCalabozo()).containsExactly(
                new Conteo(1, 1, 0, 0), new Conteo(0, 0, 0, 0), new Conteo(2, 0, 1, 1), new Conteo(0, 0, 0, 0));
    }

    @Test
    void una_ronda_de_un_calabozo_fuera_de_rango_cuenta_en_el_total_pero_no_por_calabozo() {
        Estadisticas e = Estadisticas.de(List.of(
                ronda(0, Efectividad.CRITICO), ronda(5, Efectividad.ERROR), ronda(2, Efectividad.PARCIAL)), 4);

        assertThat(e.total()).isEqualTo(new Conteo(3, 1, 1, 1));
        assertThat(e.porCalabozo()).containsExactly(
                new Conteo(0, 0, 0, 0), new Conteo(1, 0, 1, 0), new Conteo(0, 0, 0, 0), new Conteo(0, 0, 0, 0));
    }

    @Test
    void cuenta_los_combates_perdidos() {
        Estadisticas e = Estadisticas.de(List.of(
                ronda(1, Efectividad.ERROR, EstadoCombate.PERDIDO, T0),
                ronda(1, Efectividad.ERROR, EstadoCombate.EN_CURSO, T0),
                ronda(2, Efectividad.ERROR, EstadoCombate.PERDIDO, T0)), 6);

        assertThat(e.combatesPerdidos()).isEqualTo(2);
    }

    @Test
    void primera_y_ultima_jugada_son_el_minimo_y_el_maximo_aunque_lleguen_desordenadas() {
        Instant medio = T0.plusSeconds(60);
        Estadisticas e = Estadisticas.de(List.of(
                ronda(1, Efectividad.CRITICO, EstadoCombate.EN_CURSO, medio),
                ronda(1, Efectividad.CRITICO, EstadoCombate.EN_CURSO, T0.plusSeconds(120)),
                ronda(1, Efectividad.CRITICO, EstadoCombate.EN_CURSO, T0)), 6);

        assertThat(e.primeraJugada()).isEqualTo(T0);
        assertThat(e.ultimaJugada()).isEqualTo(T0.plusSeconds(120));
    }
}
