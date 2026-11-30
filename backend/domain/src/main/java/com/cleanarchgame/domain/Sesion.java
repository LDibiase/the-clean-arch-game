package com.cleanarchgame.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Sesión abierta con un token del que solo se guarda el hash. Las de admin no pertenecen a ningún jugador
 * ({@code jugadorId} es null).
 */
public record Sesion(String hashDeToken, UUID jugadorId, boolean esAdmin, Instant creadaEn, Instant venceEn) {

    private static final Duration DURACION_JUGADOR = Duration.ofDays(30);
    private static final Duration DURACION_ADMIN = Duration.ofHours(12);

    public static Sesion deJugador(String hashDeToken, UUID jugadorId, Instant ahora) {
        Validacion.requerido(jugadorId, "El id del jugador");
        Validacion.requerido(ahora, "El instante actual");
        return new Sesion(hashDeToken, jugadorId, false, ahora, ahora.plus(DURACION_JUGADOR));
    }

    public static Sesion deAdmin(String hashDeToken, Instant ahora) {
        Validacion.requerido(ahora, "El instante actual");
        return new Sesion(hashDeToken, null, true, ahora, ahora.plus(DURACION_ADMIN));
    }

    /** Vence justo en {@code venceEn}: desde ese instante ya no vale. */
    public boolean vencida(Instant ahora) {
        return !ahora.isBefore(venceEn);
    }
}
