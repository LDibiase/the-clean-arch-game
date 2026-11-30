package com.cleanarchgame.application.port;

/** Puerto de salida: los tokens de sesión. El cliente recibe el token; el servidor guarda solo su hash. */
public interface GeneradorDeTokens {

    /** Un token nuevo, aleatorio e imposible de adivinar. */
    String nuevo();

    /** El hash con el que se guarda y se busca la sesión de ese token. Siempre el mismo para el mismo token. */
    String hashDe(String token);
}
