package com.cleanarchgame.application;

import com.cleanarchgame.application.port.CalabozoRepository;
import com.cleanarchgame.application.port.PartidaRepository;
import com.cleanarchgame.application.vista.VistaPartida;
import com.cleanarchgame.application.vista.VistaPartidaAssembler;
import com.cleanarchgame.domain.Barajador;
import com.cleanarchgame.domain.Partida;
import java.util.UUID;

/** Empieza el combate contra un enemigo del calabozo actual. */
public class IniciarCombateUseCase {

    private final PartidaRepository partidas;
    private final CalabozoRepository calabozos;
    private final Barajador barajador;
    private final VistaPartidaAssembler assembler;

    public IniciarCombateUseCase(PartidaRepository partidas, CalabozoRepository calabozos, Barajador barajador,
            VistaPartidaAssembler assembler) {
        this.partidas = partidas;
        this.calabozos = calabozos;
        this.barajador = barajador;
        this.assembler = assembler;
    }

    public VistaPartida ejecutar(UUID jugadorId, String enemigoId) {
        Partida partida = partidas.buscar(jugadorId)
                .orElseThrow(() -> new NoEncontradoException("No existe el jugador " + jugadorId));
        partida.iniciarCombate(calabozos.buscar(partida.calabozoActual()), enemigoId, barajador);
        partidas.guardar(partida);
        return assembler.ensamblar(partida);
    }
}
