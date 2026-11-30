package com.cleanarchgame.adapters.web;

import com.cleanarchgame.application.Identidad;
import com.cleanarchgame.application.ResolverSesionUseCase;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Quién hace el pedido, según el header {@code Authorization: Bearer <token>}. Los controllers lo llaman a mano antes
 * de su caso de uso: así se ve en cada ruta quién puede usarla. Sin header, con otro esquema o con un token que no es
 * el de una sesión abierta, el caso de uso lanza {@link com.cleanarchgame.application.SesionInvalidaException} (401);
 * una sesión válida en una ruta que no es para su rol lanza {@link ProhibidoException} (403).
 */
@Component
public class SesionResolver {

    private static final String ESQUEMA = "Bearer ";

    private final ResolverSesionUseCase resolver;
    private final UseCaseTransaccional transaccion;

    public SesionResolver(ResolverSesionUseCase resolver, UseCaseTransaccional transaccion) {
        this.resolver = resolver;
        this.transaccion = transaccion;
    }

    /** El jugador de la sesión. El administrador no tiene partida: en las rutas del jugador es un 403. */
    public UUID jugador(String authorization) {
        Identidad identidad = identidad(authorization);
        if (identidad.esAdmin()) {
            throw new ProhibidoException();
        }
        return identidad.jugadorId();
    }

    /** Que la sesión sea la del administrador; la de un jugador es un 403. */
    public void admin(String authorization) {
        if (!identidad(authorization).esAdmin()) {
            throw new ProhibidoException();
        }
    }

    /**
     * El token del header, o {@code null} si no hay header o no es del esquema {@code Bearer}. Como en todo HTTP, el
     * nombre del esquema no distingue mayúsculas.
     */
    static String token(String authorization) {
        if (authorization == null || !authorization.regionMatches(true, 0, ESQUEMA, 0, ESQUEMA.length())) {
            return null;
        }
        return authorization.substring(ESQUEMA.length()).trim();
    }

    private Identidad identidad(String authorization) {
        String token = token(authorization);
        return transaccion.ejecutar(() -> resolver.ejecutar(token));
    }

    /** La sesión es válida, pero su rol no puede usar esta ruta. */
    public static class ProhibidoException extends RuntimeException {

        public ProhibidoException() {
            super("No tenés permiso para esto.");
        }
    }
}
