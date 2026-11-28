package com.cleanarchgame.application.fakes;

import com.cleanarchgame.application.NoEncontradoException;
import com.cleanarchgame.application.port.CalabozoRepository;
import com.cleanarchgame.domain.Calabozo;
import java.util.List;

/** Calabozos en memoria, numerados según su posición (el primero es el 1). */
public class FakeCalabozoRepository implements CalabozoRepository {

    private final List<Calabozo> calabozos;

    public FakeCalabozoRepository(Calabozo... calabozos) {
        this.calabozos = List.of(calabozos);
    }

    @Override
    public Calabozo buscar(int numero) {
        return calabozos.stream()
                .filter(c -> c.numero() == numero)
                .findFirst()
                .orElseThrow(() -> new NoEncontradoException("No existe el calabozo " + numero));
    }

    @Override
    public int cantidad() {
        return calabozos.size();
    }
}
