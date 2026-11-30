package com.cleanarchgame.application;

import com.cleanarchgame.application.port.CalabozoRepository;
import com.cleanarchgame.application.port.PartidaRepository;
import com.cleanarchgame.application.port.RegistroDeRondas;
import com.cleanarchgame.application.vista.VistaPartidaAssembler;
import com.cleanarchgame.application.vista.VistaOpcion;
import com.cleanarchgame.application.vista.VistaRonda;
import com.cleanarchgame.domain.Barajador;
import com.cleanarchgame.domain.Calabozo;
import com.cleanarchgame.domain.Combate;
import com.cleanarchgame.domain.Partida;
import com.cleanarchgame.domain.RondaJugada;
import com.cleanarchgame.domain.ResultadoRonda;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

/**
 * Lanza un hechizo en el combate abierto y devuelve el resultado junto con la partida actualizada. Cada hechizo
 * lanzado se anota en el registro de rondas; uno rechazado no deja nada.
 */
public class LanzarHechizoUseCase {

    private final PartidaRepository partidas;
    private final CalabozoRepository calabozos;
    private final Barajador barajador;
    private final VistaPartidaAssembler assembler;
    private final RegistroDeRondas registro;
    private final Clock reloj;

    public LanzarHechizoUseCase(PartidaRepository partidas, CalabozoRepository calabozos, Barajador barajador,
            VistaPartidaAssembler assembler, RegistroDeRondas registro, Clock reloj) {
        this.partidas = partidas;
        this.calabozos = calabozos;
        this.barajador = barajador;
        this.assembler = assembler;
        this.registro = registro;
        this.reloj = reloj;
    }

    // Temporal hasta que el adapter web pase a registrar rondas: no anota nada.
    public LanzarHechizoUseCase(PartidaRepository partidas, CalabozoRepository calabozos, Barajador barajador,
            VistaPartidaAssembler assembler) {
        this(partidas, calabozos, barajador, assembler, new RegistroDeRondas() {
            @Override
            public void anotar(RondaJugada ronda) {}

            @Override
            public List<RondaJugada> deJugador(UUID jugadorId) {
                return List.of();
            }
        }, Clock.systemUTC());
    }

    public VistaRonda ejecutar(UUID jugadorId, int ronda, String hechizoId) {
        Partida partida = partidas.buscar(jugadorId).orElseThrow(() -> NoEncontradoException.jugador(jugadorId));
        Calabozo calabozo = calabozos.buscar(partida.calabozoActual());
        ResultadoRonda resultado = partida.lanzarHechizo(ronda, hechizoId, calabozo, barajador);
        partidas.guardar(partida);
        Combate combate = partida.combateEn(calabozo).orElseThrow();
        registro.anotar(new RondaJugada(jugadorId, ronda, calabozo.numero(), combate.enemigoId(),
                resultado.situacionId(), resultado.hechizoId(), resultado.efectividad(), combate.estado(),
                reloj.instant()));
        return new VistaRonda(resultado.efectividad().name(), resultado.explicacion(), resultado.codigoArreglado(),
                resultado.danio(), otrasOpciones(resultado), assembler.ensamblar(partida));
    }

    private static List<VistaOpcion> otrasOpciones(ResultadoRonda resultado) {
        return resultado.otrasOpciones().stream()
                .map(o -> new VistaOpcion(o.nombre(), o.efectividad().name(), o.explicacion()))
                .toList();
    }
}
