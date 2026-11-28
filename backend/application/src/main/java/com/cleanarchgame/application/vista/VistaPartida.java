package com.cleanarchgame.application.vista;

/** Lo que ve el jugador de su partida. {@code combate} es null si no hay uno. */
public record VistaPartida(String apodo, VistaCalabozo calabozo, VistaCombate combate,
        boolean puedeBajar, boolean terminada, String caminoElegido, String repoUrl) {}
