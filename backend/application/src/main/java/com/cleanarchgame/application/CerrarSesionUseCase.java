package com.cleanarchgame.application;

import com.cleanarchgame.application.port.GeneradorDeTokens;
import com.cleanarchgame.application.port.SesionRepository;

/** Cierra la sesión de un token; las demás del mismo jugador siguen abiertas. Un token desconocido no hace nada. */
public class CerrarSesionUseCase {

    private final SesionRepository sesiones;
    private final GeneradorDeTokens tokens;

    public CerrarSesionUseCase(SesionRepository sesiones, GeneradorDeTokens tokens) {
        this.sesiones = sesiones;
        this.tokens = tokens;
    }

    public void ejecutar(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        sesiones.borrar(tokens.hashDe(token));
    }
}
