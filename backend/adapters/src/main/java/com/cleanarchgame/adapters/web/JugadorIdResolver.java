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
            String recortado = valorDelHeader.trim();
            UUID uuid = UUID.fromString(recortado);
            // UUID.fromString acepta formas laxas como "1-2-3-4-5": solo vale la forma canónica de 36 caracteres.
            if (uuid.toString().equalsIgnoreCase(recortado)) {
                return uuid;
            }
        } catch (IllegalArgumentException e) {
            // cae al error de abajo
        }
        throw new JugadorInvalidoException("El header " + HEADER + " debe ser un UUID");
    }

    /** El header falta o no es un UUID. */
    public static class JugadorInvalidoException extends RuntimeException {

        public JugadorInvalidoException(String mensaje) {
            super(mensaje);
        }
    }
}
