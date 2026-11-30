package com.cleanarchgame.application.vista;

import java.util.List;

/**
 * Lo que jugó un jugador. {@code porCalabozo} tiene un conteo por calabozo del juego; {@code caminoElegido} es el
 * nombre del camino o null; las fechas son ISO-8601 y son null si no lanzó ningún hechizo.
 */
public record VistaEstadisticas(String apodo, int calabozoActual, boolean terminada, String caminoElegido,
        VistaConteo total, List<VistaConteo> porCalabozo, int combatesPerdidos,
        String primeraJugada, String ultimaJugada) {}
