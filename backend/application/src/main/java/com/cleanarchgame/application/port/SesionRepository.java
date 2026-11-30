package com.cleanarchgame.application.port;

import com.cleanarchgame.domain.Sesion;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: las sesiones abiertas. Se guardan y se buscan por el hash del token, nunca por el token. */
public interface SesionRepository {

    void guardar(Sesion sesion);

    Optional<Sesion> buscar(String hashDeToken);

    /** Si no hay ninguna sesión con ese hash, no hace nada. */
    void borrar(String hashDeToken);

    /** Todas las sesiones del jugador, vigentes o no. */
    void borrarDe(UUID jugadorId);

    /** Todas las sesiones que ya vencieron en {@code ahora}, de cualquier jugador y del admin; las vigentes quedan. */
    void borrarVencidas(Instant ahora);

    /** Todas las sesiones del administrador, vigentes o no; las de los jugadores quedan. */
    void borrarDeAdmin();
}
