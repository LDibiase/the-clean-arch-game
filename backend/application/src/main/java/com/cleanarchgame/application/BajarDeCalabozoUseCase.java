package com.cleanarchgame.application;

import com.cleanarchgame.application.port.CalabozoRepository;
import com.cleanarchgame.application.port.PartidaRepository;
import com.cleanarchgame.application.vista.VistaPartida;
import com.cleanarchgame.application.vista.VistaPartidaAssembler;
import com.cleanarchgame.domain.Partida;
import java.util.UUID;

/** Baja al calabozo siguiente, una vez vencido el boss del actual. */
public class BajarDeCalabozoUseCase {

    private final PartidaRepository partidas;
    private final CalabozoRepository calabozos;
    private final VistaPartidaAssembler assembler;

    public BajarDeCalabozoUseCase(PartidaRepository partidas, CalabozoRepository calabozos,
            VistaPartidaAssembler assembler) {
        this.partidas = partidas;
        this.calabozos = calabozos;
        this.assembler = assembler;
    }

    public VistaPartida ejecutar(UUID jugadorId) {
        Partida partida = partidas.buscar(jugadorId)
                .orElseThrow(() -> new NoEncontradoException("No existe el jugador " + jugadorId));
        partida.bajar(calabozos.buscar(partida.calabozoActual()), calabozos.cantidad());
        partidas.guardar(partida);
        return assembler.ensamblar(partida);
    }
}
