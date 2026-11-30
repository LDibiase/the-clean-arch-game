package com.cleanarchgame.adapters.persistence;

import com.cleanarchgame.application.port.SesionRepository;
import com.cleanarchgame.domain.Sesion;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Adapter de persistencia del puerto {@link SesionRepository} sobre Postgres. Exige una transacción abierta. */
@Repository
public class SesionJpaRepository implements SesionRepository {

    private final SesionSpringDataRepository repository;

    public SesionJpaRepository(SesionSpringDataRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void guardar(Sesion sesion) {
        SesionEntity entity = repository.findById(sesion.hashDeToken())
                .orElseGet(() -> new SesionEntity(sesion.hashDeToken()));
        entity.jugadorId = sesion.jugadorId();
        entity.esAdmin = sesion.esAdmin();
        entity.creadaEn = sesion.creadaEn();
        entity.venceEn = sesion.venceEn();
        repository.saveAndFlush(entity);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Sesion> buscar(String hashDeToken) {
        return repository.findById(hashDeToken).map(entity -> new Sesion(entity.hashToken, entity.jugadorId,
                entity.esAdmin, entity.creadaEn, entity.venceEn));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void borrar(String hashDeToken) {
        repository.findById(hashDeToken).ifPresent(repository::delete);
        repository.flush();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void borrarDe(UUID jugadorId) {
        repository.borrarDe(jugadorId);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void borrarVencidas(Instant ahora) {
        repository.borrarVencidas(ahora);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void borrarDeAdmin() {
        repository.borrarDeAdmin();
    }
}
