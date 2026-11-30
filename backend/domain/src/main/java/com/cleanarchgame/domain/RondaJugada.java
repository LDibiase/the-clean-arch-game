package com.cleanarchgame.domain;

import java.time.Instant;
import java.util.UUID;

/** Un hechizo lanzado por un jugador, tal como se registra para sus estadísticas. */
public record RondaJugada(UUID jugadorId, int ronda, int calabozo, String enemigoId, String situacionId,
        String hechizoId, Efectividad efectividad, EstadoCombate estadoCombate, Instant jugadaEn) {}
