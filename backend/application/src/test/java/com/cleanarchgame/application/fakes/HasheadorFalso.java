package com.cleanarchgame.application.fakes;

import com.cleanarchgame.application.port.HasheadorDeContrasenas;

/**
 * "Hashea" anteponiendo {@code hash:}, para que el test vea qué se guardó en lugar de la clave, y cuenta cuántas
 * veces se comparó: así se nota si un intento fallido se ahorró el trabajo del hash.
 */
public class HasheadorFalso implements HasheadorDeContrasenas {

    private int llamadasACoincide;

    @Override
    public String hashear(String clave) {
        return "hash:" + clave;
    }

    @Override
    public boolean coincide(String clave, String hash) {
        llamadasACoincide++;
        return hashear(clave).equals(hash);
    }

    public int llamadasACoincide() {
        return llamadasACoincide;
    }
}
