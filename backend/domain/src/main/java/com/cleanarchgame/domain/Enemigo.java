package com.cleanarchgame.domain;

import java.util.List;
import java.util.Objects;

public record Enemigo(String id, String nombre, TipoEnemigo tipo, String concepto, List<Situacion> situaciones) {

    public Enemigo {
        Validacion.texto(id, "El id del enemigo");
        Validacion.texto(nombre, "El nombre del enemigo " + id);
        Validacion.requerido(tipo, "El tipo del enemigo " + id);
        Validacion.texto(concepto, "El concepto del enemigo " + id);
        Validacion.requerido(situaciones, "Las situaciones del enemigo " + id);
        situaciones = List.copyOf(situaciones);
        validarSituaciones(id, tipo, situaciones);
    }

    private static void validarSituaciones(String id, TipoEnemigo tipo, List<Situacion> situaciones) {
        long comunes = situaciones.stream().filter(s -> s.camino() == null).count();
        if (tipo != TipoEnemigo.BOSS_FINAL && comunes != situaciones.size()) {
            throw new IllegalArgumentException(
                    "El enemigo " + id + " (" + tipo + ") no admite situaciones con camino");
        }
        switch (tipo) {
            case MENOR -> exigirMinimo(id, "situaciones", comunes, 3);
            case BOSS -> exigirMinimo(id, "situaciones", comunes, 6);
            case BOSS_FINAL -> {
                exigirMinimo(id, "situaciones comunes (sin camino)", comunes, 4);
                for (Camino camino : Camino.values()) {
                    long delCamino = situaciones.stream().filter(s -> s.camino() == camino).count();
                    exigirMinimo(id, "situaciones del camino " + camino, delCamino, 3);
                }
            }
        }
    }

    private static void exigirMinimo(String id, String que, long actual, long minimo) {
        if (actual < minimo) {
            throw new IllegalArgumentException(
                    "El enemigo " + id + " requiere al menos " + minimo + " " + que + ", tiene " + actual);
        }
    }

    /** Situaciones del camino dado; con {@code null}, las comunes (sin camino), en orden. */
    public List<Situacion> situacionesDe(Camino caminoONull) {
        return situaciones.stream().filter(s -> Objects.equals(s.camino(), caminoONull)).toList();
    }
}
