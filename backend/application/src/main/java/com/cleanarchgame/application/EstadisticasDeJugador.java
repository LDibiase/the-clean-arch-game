package com.cleanarchgame.application;

import com.cleanarchgame.application.port.CalabozoRepository;
import com.cleanarchgame.application.port.RegistroDeRondas;
import com.cleanarchgame.application.vista.VistaConteo;
import com.cleanarchgame.domain.Estadisticas;
import java.util.UUID;

/** Calcula las estadísticas de un jugador a partir de sus rondas; lo comparten los casos de uso que las muestran. */
final class EstadisticasDeJugador {

    private EstadisticasDeJugador() {}

    static Estadisticas de(UUID jugadorId, RegistroDeRondas rondas, CalabozoRepository calabozos) {
        return Estadisticas.de(rondas.deJugador(jugadorId), calabozos.cantidad());
    }

    static VistaConteo vista(Estadisticas.Conteo conteo) {
        return new VistaConteo(conteo.lanzados(), conteo.criticos(), conteo.parciales(), conteo.errores(),
                conteo.porcentajeDeCriticos());
    }
}
