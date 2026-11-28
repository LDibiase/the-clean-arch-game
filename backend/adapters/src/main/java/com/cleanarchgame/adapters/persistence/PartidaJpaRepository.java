package com.cleanarchgame.adapters.persistence;

import com.cleanarchgame.application.port.PartidaRepository;
import com.cleanarchgame.domain.Partida;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adapter de persistencia del puerto {@link PartidaRepository} sobre Postgres.
 *
 * <p>Precondición: quien llama abre una única transacción que envuelve el {@code buscar} y el {@code guardar} de un
 * mismo caso de uso. Así {@code guardar} recibe la misma entity gestionada que leyó {@code buscar}, con la versión
 * que el caso de uso vio, y si otra transacción la modificó en el medio el flush falla con
 * {@code ObjectOptimisticLockingFailureException}, que se deja propagar. Sin esa transaction cada llamada abriría la
 * suya, {@code guardar} leería la versión vigente y una escritura concurrente se pisaría sin aviso; por eso ambos
 * métodos son {@code MANDATORY} y fallan con {@code IllegalTransactionStateException} si falta.
 */
@Repository
public class PartidaJpaRepository implements PartidaRepository {

    private final PartidaSpringDataRepository repository;

    public PartidaJpaRepository(PartidaSpringDataRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Partida> buscar(UUID jugadorId) {
        return repository.findById(jugadorId).map(PartidaMapper::aDominio);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void guardar(Partida partida) {
        PartidaEntity entity = repository.findById(partida.jugadorId())
                .orElseGet(() -> new PartidaEntity(partida.jugadorId()));
        PartidaMapper.copiarA(partida, entity);
        entity.actualizadaEn = Instant.now();
        repository.save(entity);
    }
}
