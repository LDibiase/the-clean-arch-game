package com.cleanarchgame.application.fakes;

import com.cleanarchgame.application.port.PartidaRepository;
import com.cleanarchgame.domain.Partida;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Repositorio en memoria que cuenta cuántas veces se guardó. */
public class FakePartidaRepository implements PartidaRepository {

    private final Map<UUID, Partida> partidas = new HashMap<>();
    private int guardados;

    @Override
    public Optional<Partida> buscar(UUID jugadorId) {
        return Optional.ofNullable(partidas.get(jugadorId));
    }

    @Override
    public void guardar(Partida partida) {
        partidas.put(partida.jugadorId(), partida);
        guardados++;
    }

    /** Deja una partida ya existente sin contarla como un guardado de un caso de uso. */
    public void precargar(Partida partida) {
        partidas.put(partida.jugadorId(), partida);
    }

    public int guardados() {
        return guardados;
    }
}
