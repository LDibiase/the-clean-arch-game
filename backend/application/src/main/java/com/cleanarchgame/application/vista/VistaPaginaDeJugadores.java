package com.cleanarchgame.application.vista;

import java.util.List;

/** Una página del listado de jugadores; {@code pagina} cuenta desde 0. */
public record VistaPaginaDeJugadores(List<VistaJugador> jugadores, int pagina, boolean haySiguiente) {}
