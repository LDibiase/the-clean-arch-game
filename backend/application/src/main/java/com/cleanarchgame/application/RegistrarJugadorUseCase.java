package com.cleanarchgame.application;

import com.cleanarchgame.application.port.PartidaRepository;
import com.cleanarchgame.application.vista.VistaPartida;
import com.cleanarchgame.application.vista.VistaPartidaAssembler;
import com.cleanarchgame.domain.Partida;
import java.util.UUID;

/** Crea la partida de un jugador nuevo; si ya existe, la devuelve sin cambiarla. */
public class RegistrarJugadorUseCase {

    private final PartidaRepository partidas;
    private final VistaPartidaAssembler assembler;

    public RegistrarJugadorUseCase(PartidaRepository partidas, VistaPartidaAssembler assembler) {
        this.partidas = partidas;
        this.assembler = assembler;
    }

    public VistaPartida ejecutar(UUID jugadorId, String apodo) {
        Partida partida = partidas.buscar(jugadorId).orElse(null);
        if (partida == null) {
            partida = Partida.nueva(jugadorId, apodo);
            partidas.guardar(partida);
        }
        return assembler.ensamblar(partida);
    }
}
