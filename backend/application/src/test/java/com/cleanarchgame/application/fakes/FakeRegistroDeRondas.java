package com.cleanarchgame.application.fakes;

import com.cleanarchgame.application.port.RegistroDeRondas;
import com.cleanarchgame.domain.RondaJugada;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Registro de rondas en memoria, en el orden en que se anotaron. */
public class FakeRegistroDeRondas implements RegistroDeRondas {

    private final List<RondaJugada> rondas = new ArrayList<>();

    @Override
    public void anotar(RondaJugada ronda) {
        rondas.add(ronda);
    }

    @Override
    public List<RondaJugada> deJugador(UUID jugadorId) {
        return rondas.stream().filter(r -> r.jugadorId().equals(jugadorId)).toList();
    }

    public List<RondaJugada> todas() {
        return List.copyOf(rondas);
    }
}
