package com.cleanarchgame.application.vista;

/** Una fila del listado de jugadores del administrador. {@code ultimaJugada} es ISO-8601, o null si no jugó. */
public record VistaJugador(String id, String apodo, int calabozoActual, boolean terminada,
        int porcentajeDeCriticos, String ultimaJugada) {}
