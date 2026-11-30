package com.cleanarchgame.application;

import com.cleanarchgame.application.port.GeneradorDeTokens;
import com.cleanarchgame.application.port.SesionRepository;
import com.cleanarchgame.domain.Sesion;
import java.time.Clock;

/** Dice quién está detrás de un token. Una sesión vencida se borra al encontrarla, y cuenta como si no existiera. */
public class ResolverSesionUseCase {

    private static final String SESION_INVALIDA = "Tu sesión terminó. Volvé a entrar.";

    private final SesionRepository sesiones;
    private final GeneradorDeTokens tokens;
    private final Clock reloj;

    public ResolverSesionUseCase(SesionRepository sesiones, GeneradorDeTokens tokens, Clock reloj) {
        this.sesiones = sesiones;
        this.tokens = tokens;
        this.reloj = reloj;
    }

    public Identidad ejecutar(String token) {
        if (token == null || token.isBlank()) {
            throw new SesionInvalidaException(SESION_INVALIDA);
        }
        String hash = tokens.hashDe(token);
        Sesion sesion = sesiones.buscar(hash).orElseThrow(() -> new SesionInvalidaException(SESION_INVALIDA));
        if (sesion.vencida(reloj.instant())) {
            sesiones.borrar(hash);
            throw new SesionInvalidaException(SESION_INVALIDA);
        }
        return new Identidad(sesion.jugadorId(), sesion.esAdmin());
    }
}
