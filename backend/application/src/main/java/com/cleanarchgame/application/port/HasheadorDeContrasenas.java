package com.cleanarchgame.application.port;

/** Puerto de salida: cómo se convierte una contraseña en un hash que se puede guardar, y cómo se la compara con él. */
public interface HasheadorDeContrasenas {

    String hashear(String clave);

    /** Si la clave es la que produjo el hash. Con un hash mal formado devuelve false, sin lanzar. */
    boolean coincide(String clave, String hash);
}
