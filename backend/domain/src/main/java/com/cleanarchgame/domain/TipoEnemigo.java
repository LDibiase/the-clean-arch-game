package com.cleanarchgame.domain;

public enum TipoEnemigo {
    MENOR(4, 4),
    BOSS(10, 10),
    BOSS_FINAL(14, 8);

    private final int vida;
    private final int vidaFaseComun;

    TipoEnemigo(int vida, int vidaFaseComun) {
        this.vida = vida;
        this.vidaFaseComun = vidaFaseComun;
    }

    public int vida() {
        return vida;
    }

    /** Vida que se debe agotar antes de la fase de camino; igual a {@link #vida()} salvo en el boss final. */
    public int vidaFaseComun() {
        return vidaFaseComun;
    }
}
