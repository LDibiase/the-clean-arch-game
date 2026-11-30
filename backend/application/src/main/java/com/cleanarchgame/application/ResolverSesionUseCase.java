package com.cleanarchgame.application;

import com.cleanarchgame.application.port.GeneradorDeTokens;
import com.cleanarchgame.application.port.SesionRepository;
import com.cleanarchgame.domain.Sesion;
import java.time.Clock;
import java.util.Optional;

/**
 * Dice quién está detrás de un token. Una sesión vencida cuenta como si no existiera, y una de admin también cuando el
 * servidor ya no tiene un administrador configurado. No borra nada: lo haría dentro de una transacción que la excepción
 * deshace. Las vencidas se barren al entrar ({@link IniciarSesionUseCase}).
 */
public class ResolverSesionUseCase {

    private static final String SESION_INVALIDA = "Tu sesión terminó. Volvé a entrar.";

    private final SesionRepository sesiones;
    private final GeneradorDeTokens tokens;
    private final Optional<CredencialesDeAdmin> admin;
    private final Clock reloj;

    public ResolverSesionUseCase(SesionRepository sesiones, GeneradorDeTokens tokens,
            Optional<CredencialesDeAdmin> admin, Clock reloj) {
        this.sesiones = sesiones;
        this.tokens = tokens;
        this.admin = admin;
        this.reloj = reloj;
    }

    public Identidad ejecutar(String token) {
        if (token == null || token.isBlank()) {
            throw new SesionInvalidaException(SESION_INVALIDA);
        }
        Sesion sesion = sesiones.buscar(tokens.hashDe(token))
                .filter(s -> !s.vencida(reloj.instant()))
                .filter(s -> !s.esAdmin() || admin.isPresent())
                .orElseThrow(() -> new SesionInvalidaException(SESION_INVALIDA));
        return new Identidad(sesion.jugadorId(), sesion.esAdmin());
    }
}
