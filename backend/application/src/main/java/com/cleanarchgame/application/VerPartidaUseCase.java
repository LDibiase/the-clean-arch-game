package com.cleanarchgame.application;

import com.cleanarchgame.application.port.PartidaRepository;
import com.cleanarchgame.application.vista.VistaPartida;
import com.cleanarchgame.application.vista.VistaPartidaAssembler;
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
        return assembler.ensamblar(partidas.buscar(jugadorId)
                .orElseThrow(() -> new NoEncontradoException("No existe el jugador " + jugadorId)));
    }
}
