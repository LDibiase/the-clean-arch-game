package com.cleanarchgame.application.fakes;

import com.cleanarchgame.application.port.SesionRepository;
import com.cleanarchgame.domain.Sesion;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Sesiones en memoria, por el hash de su token. */
public class FakeSesionRepository implements SesionRepository {

    private final Map<String, Sesion> sesiones = new HashMap<>();

    @Override
    public void guardar(Sesion sesion) {
        sesiones.put(sesion.hashDeToken(), sesion);
    }

    @Override
    public Optional<Sesion> buscar(String hashDeToken) {
        return Optional.ofNullable(sesiones.get(hashDeToken));
    }

    @Override
    public void borrar(String hashDeToken) {
        sesiones.remove(hashDeToken);
    }

    @Override
    public void borrarDe(UUID jugadorId) {
        sesiones.values().removeIf(s -> jugadorId.equals(s.jugadorId()));
    }

    @Override
    public void borrarVencidas(Instant ahora) {
        sesiones.values().removeIf(s -> s.vencida(ahora));
    }

    @Override
    public void borrarDeAdmin() {
        sesiones.values().removeIf(Sesion::esAdmin);
    }

    public List<Sesion> todas() {
        return List.copyOf(sesiones.values());
    }
}
