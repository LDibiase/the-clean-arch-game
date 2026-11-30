package com.cleanarchgame.application;

import com.cleanarchgame.application.port.CalabozoRepository;
import com.cleanarchgame.application.port.CuentaRepository;
import com.cleanarchgame.application.port.PartidaRepository;
import com.cleanarchgame.application.port.RegistroDeRondas;
import com.cleanarchgame.application.vista.VistaEstadisticas;
import com.cleanarchgame.domain.Camino;
import com.cleanarchgame.domain.Cuenta;
import com.cleanarchgame.domain.Estadisticas;
import com.cleanarchgame.domain.Partida;
import java.time.Instant;
import java.util.UUID;

/** Resume lo que jugó un jugador: hechizos por efectividad, en total y por calabozo, y combates perdidos. */
public class VerEstadisticasUseCase {

    private final CuentaRepository cuentas;
    private final PartidaRepository partidas;
    private final RegistroDeRondas rondas;
    private final CalabozoRepository calabozos;

    public VerEstadisticasUseCase(CuentaRepository cuentas, PartidaRepository partidas, RegistroDeRondas rondas,
            CalabozoRepository calabozos) {
        this.cuentas = cuentas;
        this.partidas = partidas;
        this.rondas = rondas;
        this.calabozos = calabozos;
    }

    public VistaEstadisticas ejecutar(UUID jugadorId) {
        Cuenta cuenta = cuentas.buscar(jugadorId).orElseThrow(() -> NoEncontradoException.jugador(jugadorId));
        Partida partida = partidas.buscar(jugadorId).orElseThrow(() -> NoEncontradoException.jugador(jugadorId));
        Estadisticas estadisticas = EstadisticasDeJugador.de(jugadorId, rondas, calabozos);
        return new VistaEstadisticas(cuenta.apodo(), partida.calabozoActual(), partida.terminada(),
                partida.caminoElegido().map(Camino::name).orElse(null),
                EstadisticasDeJugador.vista(estadisticas.total()),
                estadisticas.porCalabozo().stream().map(EstadisticasDeJugador::vista).toList(),
                estadisticas.combatesPerdidos(), iso(estadisticas.primeraJugada()), iso(estadisticas.ultimaJugada()));
    }

    static String iso(Instant instante) {
        return instante == null ? null : instante.toString();
    }
}
