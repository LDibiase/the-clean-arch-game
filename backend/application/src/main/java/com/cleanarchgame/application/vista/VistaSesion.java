package com.cleanarchgame.application.vista;

/**
 * Lo que recibe quien se registra o entra: el token de su sesión, su rol ({@code JUGADOR} o {@code ADMIN}) y su
 * partida, que es null para el administrador.
 */
public record VistaSesion(String token, String rol, VistaPartida partida) {

    public static VistaSesion deJugador(String token, VistaPartida partida) {
        return new VistaSesion(token, "JUGADOR", partida);
    }

    public static VistaSesion deAdmin(String token) {
        return new VistaSesion(token, "ADMIN", null);
    }

    /** Sin el token, que es la llave de la sesión, para que se pueda loguear sin filtrarlo. */
    @Override
    public String toString() {
        return "VistaSesion[token=***, rol=" + rol + ", partida=" + partida + "]";
    }
}
