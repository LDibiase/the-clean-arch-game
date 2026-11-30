package com.cleanarchgame.application.fakes;

import com.cleanarchgame.application.RegistrarJugadorUseCase;
import com.cleanarchgame.application.port.CuentaRepository;
import com.cleanarchgame.domain.Cuenta;
import com.cleanarchgame.domain.DatoInvalidoException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Cuentas en memoria, por id. Busca por apodo y por fragmento recorriéndolas todas: en un test son pocas. */
public class FakeCuentaRepository implements CuentaRepository {

    private final Map<UUID, Cuenta> cuentas = new HashMap<>();

    @Override
    public Optional<Cuenta> buscar(UUID jugadorId) {
        return Optional.ofNullable(cuentas.get(jugadorId));
    }

    @Override
    public Optional<Cuenta> buscarPorApodo(String apodoNormalizado) {
        return cuentas.values().stream().filter(c -> c.apodoNormalizado().equals(apodoNormalizado)).findFirst();
    }

    /** Como promete el puerto: un apodo que ya es de otra cuenta no se guarda. */
    @Override
    public void guardar(Cuenta cuenta) {
        boolean deOtra = buscarPorApodo(cuenta.apodoNormalizado())
                .filter(otra -> !otra.jugadorId().equals(cuenta.jugadorId()))
                .isPresent();
        if (deOtra) {
            throw new DatoInvalidoException(RegistrarJugadorUseCase.APODO_EN_USO);
        }
        cuentas.put(cuenta.jugadorId(), cuenta);
    }

    @Override
    public List<Cuenta> buscarPorFragmento(String fragmentoNormalizado, int desde, int cuantas) {
        return cuentas.values().stream()
                .filter(c -> c.apodoNormalizado().contains(fragmentoNormalizado))
                .sorted(Comparator.comparing(Cuenta::apodoNormalizado))
                .skip(desde)
                .limit(cuantas)
                .toList();
    }

    public List<Cuenta> todas() {
        return List.copyOf(cuentas.values());
    }
}
