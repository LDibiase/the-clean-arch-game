package com.cleanarchgame.adapters.persistence;

import com.cleanarchgame.application.port.PartidaRepository;
import com.cleanarchgame.domain.Partida;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/**
 * Adapter de persistencia del puerto {@link PartidaRepository} sobre Postgres.
 *
 * <p>{@code buscar} y {@code guardar} de un mismo caso de uso corren en una única transacción abierta por quien
 * llama. Así {@code guardar} recibe la misma entity gestionada que leyó {@code buscar}, con la versión que vio, y
 * si otra transacción la modificó en el medio el flush falla con {@code ObjectOptimisticLockingFailureException},
 * que se deja propagar.
 */
@Repository
public class PartidaJpaRepository implements PartidaRepository {

    private final PartidaSpringDataRepository repository;

    public PartidaJpaRepository(PartidaSpringDataRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Partida> buscar(UUID jugadorId) {
        return repository.findById(jugadorId).map(PartidaMapper::aDominio);
    }

    @Override
    public void guardar(Partida partida) {
        PartidaEntity entity = repository.findById(partida.jugadorId())
                .orElseGet(() -> new PartidaEntity(partida.jugadorId()));
        PartidaMapper.copiarA(partida, entity);
        entity.actualizadaEn = Instant.now();
        repository.save(entity);
    }
}
