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

    /** Las sesiones del jugador que ya vencieron en {@code ahora}; las vigentes quedan. */
    void borrarVencidasDe(UUID jugadorId, Instant ahora);
}
