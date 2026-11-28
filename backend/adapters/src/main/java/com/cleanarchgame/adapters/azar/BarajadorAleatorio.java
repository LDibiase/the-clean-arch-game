package com.cleanarchgame.adapters.azar;

import com.cleanarchgame.domain.Barajador;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Barajador de producción: ordena los ids al azar sin tocar la lista recibida. */
public class BarajadorAleatorio implements Barajador {

    @Override
    public List<String> barajar(List<String> ids) {
        List<String> copia = new ArrayList<>(ids);
        Collections.shuffle(copia);
        return List.copyOf(copia);
    }
}
