package com.cleanarchgame.application.port;

import com.cleanarchgame.domain.Partida;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: dónde se guarda el progreso de cada jugador. */
public interface PartidaRepository {

    Optional<Partida> buscar(UUID jugadorId);

    void guardar(Partida partida);
}
