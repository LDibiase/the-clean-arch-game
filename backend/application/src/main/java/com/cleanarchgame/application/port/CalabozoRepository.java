package com.cleanarchgame.application.port;

import com.cleanarchgame.domain.Calabozo;

/** Puerto de salida: de dónde sale el contenido de los calabozos. */
public interface CalabozoRepository {

    /** @throws com.cleanarchgame.application.NoEncontradoException si el calabozo no existe */
    Calabozo buscar(int numero);

    /** Cantidad total de calabozos del juego. */
    int cantidad();
}
