package com.cleanarchgame.application;

import com.cleanarchgame.application.port.CalabozoRepository;
import com.cleanarchgame.application.port.PartidaRepository;
import com.cleanarchgame.application.vista.VistaPartida;
import com.cleanarchgame.application.vista.VistaPartidaAssembler;
import com.cleanarchgame.domain.Barajador;
import com.cleanarchgame.domain.Camino;
import com.cleanarchgame.domain.Partida;
import java.util.UUID;

/** Elige el camino del boss final cuando su combate espera la decisión. */
public class ElegirCaminoUseCase {

    private final PartidaRepository partidas;
    private final CalabozoRepository calabozos;
    private final Barajador barajador;
    private final VistaPartidaAssembler assembler;

    public ElegirCaminoUseCase(PartidaRepository partidas, CalabozoRepository calabozos, Barajador barajador,
            VistaPartidaAssembler assembler) {
        this.partidas = partidas;
        this.calabozos = calabozos;
        this.barajador = barajador;
        this.assembler = assembler;
    }

    public VistaPartida ejecutar(UUID jugadorId, Camino camino) {
        Partida partida = partidas.buscar(jugadorId)
                .orElseThrow(() -> new NoEncontradoException("No existe el jugador " + jugadorId));
        partida.elegirCamino(camino, calabozos.buscar(partida.calabozoActual()), barajador);
        partidas.guardar(partida);
        return assembler.ensamblar(partida);
    }
}
