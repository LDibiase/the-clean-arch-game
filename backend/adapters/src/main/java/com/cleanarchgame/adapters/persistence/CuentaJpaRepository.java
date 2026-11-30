package com.cleanarchgame.adapters.persistence;

import com.cleanarchgame.application.port.CuentaRepository;
import com.cleanarchgame.domain.Cuenta;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adapter de persistencia del puerto {@link CuentaRepository} sobre Postgres. Exige una transacción abierta, como
 * {@link PartidaJpaRepository}. Una violación de la unicidad del apodo sale de {@code guardar} como
 * {@code DataIntegrityViolationException}, no al confirmar la transacción.
 */
@Repository
public class CuentaJpaRepository implements CuentaRepository {

    private final CuentaSpringDataRepository repository;

    public CuentaJpaRepository(CuentaSpringDataRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Cuenta> buscar(UUID jugadorId) {
        return repository.findById(jugadorId).map(CuentaJpaRepository::aDominio);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Cuenta> buscarPorApodo(String apodoNormalizado) {
        return repository.findByApodoNormalizado(apodoNormalizado).map(CuentaJpaRepository::aDominio);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void guardar(Cuenta cuenta) {
        CuentaEntity entity = repository.findById(cuenta.jugadorId())
                .orElseGet(() -> new CuentaEntity(cuenta.jugadorId()));
        entity.apodo = cuenta.apodo();
        entity.apodoNormalizado = cuenta.apodoNormalizado();
        entity.hashContrasena = cuenta.hashDeContrasena();
        entity.creadaEn = cuenta.creadaEn();
        repository.saveAndFlush(entity);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public List<Cuenta> buscarPorFragmento(String fragmentoNormalizado, int desde, int cuantas) {
        return repository.buscarPorFragmento(escapar(fragmentoNormalizado), desde, cuantas).stream()
                .map(CuentaJpaRepository::aDominio)
                .toList();
    }

    /** Para que {@code %}, {@code _} y {@code \} del fragmento valgan por sí mismos y no como comodines. */
    private static String escapar(String fragmento) {
        return fragmento.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static Cuenta aDominio(CuentaEntity entity) {
        return new Cuenta(entity.jugadorId, entity.apodo, entity.hashContrasena, entity.creadaEn);
    }
}
