package com.cleanarchgame.application;

import com.cleanarchgame.application.port.CalabozoRepository;
import com.cleanarchgame.application.port.PartidaRepository;
import com.cleanarchgame.application.vista.VistaPartidaAssembler;
import com.cleanarchgame.application.vista.VistaRonda;
import com.cleanarchgame.domain.Barajador;
import com.cleanarchgame.domain.Partida;
import com.cleanarchgame.domain.ResultadoRonda;
import java.util.UUID;

/** Lanza un hechizo en el combate abierto y devuelve el resultado junto con la partida actualizada. */
public class LanzarHechizoUseCase {

    private final PartidaRepository partidas;
    private final CalabozoRepository calabozos;
    private final Barajador barajador;
    private final VistaPartidaAssembler assembler;

    public LanzarHechizoUseCase(PartidaRepository partidas, CalabozoRepository calabozos, Barajador barajador,
            VistaPartidaAssembler assembler) {
        this.partidas = partidas;
        this.calabozos = calabozos;
        this.barajador = barajador;
        this.assembler = assembler;
    }

    public VistaRonda ejecutar(UUID jugadorId, int ronda, String hechizoId) {
        Partida partida = partidas.buscar(jugadorId)
                .orElseThrow(() -> new NoEncontradoException("No existe el jugador " + jugadorId));
        ResultadoRonda resultado = partida.lanzarHechizo(ronda, hechizoId,
                calabozos.buscar(partida.calabozoActual()), barajador);
        partidas.guardar(partida);
        return new VistaRonda(resultado.efectividad().name(), resultado.explicacion(), resultado.codigoArreglado(),
                resultado.danio(), assembler.ensamblar(partida));
    }
}
