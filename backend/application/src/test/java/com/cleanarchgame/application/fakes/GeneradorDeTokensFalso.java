package com.cleanarchgame.application.fakes;

import com.cleanarchgame.application.port.GeneradorDeTokens;

/** Tokens predecibles ({@code token-1}, {@code token-2}…) con un hash que se lee a simple vista: {@code h(token-1)}. */
public class GeneradorDeTokensFalso implements GeneradorDeTokens {

    private int generados;

    @Override
    public String nuevo() {
        generados++;
        return "token-" + generados;
    }

    @Override
    public String hashDe(String token) {
        return "h(" + token + ")";
    }
}
