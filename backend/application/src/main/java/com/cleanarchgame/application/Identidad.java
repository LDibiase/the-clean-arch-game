package com.cleanarchgame.application;

import java.util.UUID;

/** Quién está detrás de una sesión: un jugador, o el administrador ({@code jugadorId} null). */
public record Identidad(UUID jugadorId, boolean esAdmin) {}
