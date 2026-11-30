package com.cleanarchgame.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Resumen de las rondas que jugó un jugador: en total y por calabozo. */
public record Estadisticas(Conteo total, List<Conteo> porCalabozo, int combatesPerdidos, Instant primeraJugada,
        Instant ultimaJugada) {

    public Estadisticas {
        porCalabozo = List.copyOf(porCalabozo);
    }

    /** Hechizos lanzados y cuántos fueron de cada efectividad. */
    public record Conteo(int lanzados, int criticos, int parciales, int errores) {

        /** Porcentaje de lanzados que fueron críticos, redondeado half-up; 0 si no lanzó ninguno. */
        public int porcentajeDeCriticos() {
            if (lanzados == 0) {
                return 0;
            }
            return (criticos * 100 * 2 + lanzados) / (lanzados * 2);
        }

        private Conteo con(Efectividad efectividad) {
            return new Conteo(lanzados + 1,
                    criticos + (efectividad == Efectividad.CRITICO ? 1 : 0),
                    parciales + (efectividad == Efectividad.PARCIAL ? 1 : 0),
                    errores + (efectividad == Efectividad.ERROR ? 1 : 0));
        }
    }

    /**
     * Cuenta las rondas. {@code porCalabozo} siempre tiene {@code totalCalabozos} elementos (el índice 0 es el
     * calabozo 1). Una ronda de un calabozo fuera de {@code 1..totalCalabozos} cuenta en el total y en ninguno de
     * ellos.
     */
    public static Estadisticas de(List<RondaJugada> rondas, int totalCalabozos) {
        Conteo cero = new Conteo(0, 0, 0, 0);
        Conteo total = cero;
        List<Conteo> porCalabozo = new ArrayList<>(Collections.nCopies(totalCalabozos, cero));
        int perdidos = 0;
        Instant primera = null;
        Instant ultima = null;
        for (RondaJugada ronda : rondas) {
            total = total.con(ronda.efectividad());
            if (ronda.calabozo() >= 1 && ronda.calabozo() <= totalCalabozos) {
                int i = ronda.calabozo() - 1;
                porCalabozo.set(i, porCalabozo.get(i).con(ronda.efectividad()));
            }
            if (ronda.estadoCombate() == EstadoCombate.PERDIDO) {
                perdidos++;
            }
            if (primera == null || ronda.jugadaEn().isBefore(primera)) {
                primera = ronda.jugadaEn();
            }
            if (ultima == null || ronda.jugadaEn().isAfter(ultima)) {
                ultima = ronda.jugadaEn();
            }
        }
        return new Estadisticas(total, porCalabozo, perdidos, primera, ultima);
    }
}
