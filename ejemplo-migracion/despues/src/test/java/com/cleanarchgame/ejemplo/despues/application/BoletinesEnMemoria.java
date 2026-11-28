package com.cleanarchgame.ejemplo.despues.application;

import com.cleanarchgame.ejemplo.despues.application.port.BoletinRepository;
import com.cleanarchgame.ejemplo.despues.domain.Boletin;
import com.cleanarchgame.ejemplo.despues.domain.Periodo;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** El puerto implementado con un Map: alcanza para probar el caso de uso sin base y sin Spring. */
class BoletinesEnMemoria implements BoletinRepository {

    private record Clave(long alumnoId, Periodo periodo) {}

    private final Map<Clave, Boletin> boletines = new HashMap<>();
    private final List<Boletin> guardados = new ArrayList<>();

    void agregar(Boletin boletin) {
        boletines.put(new Clave(boletin.alumno().id(), boletin.periodo()), boletin);
    }

    List<Boletin> guardados() {
        return guardados;
    }

    @Override
    public Optional<Boletin> buscar(long alumnoId, Periodo periodo) {
        return Optional.ofNullable(boletines.get(new Clave(alumnoId, periodo)));
    }

    @Override
    public void guardar(Boletin boletin) {
        guardados.add(boletin);
    }
}
