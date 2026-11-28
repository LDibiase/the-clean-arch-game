package com.cleanarchgame.adapters.web;

import java.util.UUID;
import org.springframework.stereotype.Component;

/** Lee el jugador del header {@code X-Jugador-Id}: no hay login, el id que genera el navegador es la identidad. */
@Component
public class JugadorIdResolver {

    public static final String HEADER = "X-Jugador-Id";

    public UUID resolver(String valorDelHeader) {
        if (valorDelHeader == null || valorDelHeader.isBlank()) {
            throw new JugadorInvalidoException("Falta el header " + HEADER);
        }
        try {
            return UUID.fromString(valorDelHeader.trim());
        } catch (IllegalArgumentException e) {
            throw new JugadorInvalidoException("El header " + HEADER + " debe ser un UUID");
        }
    }

    /** El header falta o no es un UUID. */
    public static class JugadorInvalidoException extends RuntimeException {

        public JugadorInvalidoException(String mensaje) {
            super(mensaje);
        }
    }
}
