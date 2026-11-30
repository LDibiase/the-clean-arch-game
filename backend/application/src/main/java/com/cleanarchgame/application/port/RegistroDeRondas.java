package com.cleanarchgame.application.port;

import com.cleanarchgame.domain.RondaJugada;
import java.util.List;
import java.util.UUID;

/** Puerto de salida: el historial de hechizos que lanzó cada jugador, del que salen sus estadísticas. */
public interface RegistroDeRondas {

    void anotar(RondaJugada ronda);

    /** Todas las rondas del jugador, de la más vieja a la más nueva; vacía si no jugó ninguna. */
    List<RondaJugada> deJugador(UUID jugadorId);
}
