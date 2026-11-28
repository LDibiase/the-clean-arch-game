package com.cleanarchgame.application;

import com.cleanarchgame.application.port.PartidaRepository;
import com.cleanarchgame.application.vista.VistaPartida;
import com.cleanarchgame.application.vista.VistaPartidaAssembler;
import com.cleanarchgame.domain.Partida;
import java.util.UUID;

/** Consulta la partida de un jugador. No modifica nada ni guarda. */
public class VerPartidaUseCase {

    private final PartidaRepository partidas;
    private final VistaPartidaAssembler assembler;

    public VerPartidaUseCase(PartidaRepository partidas, VistaPartidaAssembler assembler) {
        this.partidas = partidas;
        this.assembler = assembler;
    }

    public VistaPartida ejecutar(UUID jugadorId) {
        Partida partida = partidas.buscar(jugadorId).orElseThrow(() -> NoEncontradoException.jugador(jugadorId));
        return assembler.ensamblar(partida);
    }
}
