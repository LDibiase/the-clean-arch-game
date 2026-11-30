package com.cleanarchgame.adapters.persistence;

import com.cleanarchgame.application.RegistrarJugadorUseCase;
import com.cleanarchgame.application.port.CuentaRepository;
import com.cleanarchgame.domain.Cuenta;
import com.cleanarchgame.domain.DatoInvalidoException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adapter de persistencia del puerto {@link CuentaRepository} sobre Postgres. Exige una transacción abierta, como
 * {@link PartidaJpaRepository}. Un apodo que ya es de otra cuenta choca con el índice único de la base dentro de
 * {@code guardar}, no al confirmar la transacción, y sale como el {@link DatoInvalidoException} que promete el puerto;
 * cualquier otra violación de integridad sigue de largo como {@link DataIntegrityViolationException}.
 */
@Repository
public class CuentaJpaRepository implements CuentaRepository {

    /** La violación de unicidad de Postgres. */
    private static final String VIOLACION_DE_UNICIDAD = "23505";

    /** El índice único de {@code cuenta.apodo_normalizado}: la migración V3 no lo nombra, y Postgres lo llama así. */
    private static final String INDICE_UNICO_DEL_APODO = "cuenta_apodo_normalizado_key";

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

    /**
     * El {@code throws} no está de adorno: la traducción de excepciones de {@code @Repository} deja pasar tal cual solo
     * las que el método declara. Sin él, por ser un {@code IllegalArgumentException}, el {@link DatoInvalidoException}
     * llegaría convertido en un {@code InvalidDataAccessApiUsageException}, y el jugador vería un error interno.
     */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void guardar(Cuenta cuenta) throws DatoInvalidoException {
        CuentaEntity entity = repository.findById(cuenta.jugadorId())
                .orElseGet(() -> new CuentaEntity(cuenta.jugadorId()));
        entity.apodo = cuenta.apodo();
        entity.apodoNormalizado = cuenta.apodoNormalizado();
        entity.hashContrasena = cuenta.hashDeContrasena();
        entity.creadaEn = cuenta.creadaEn();
        try {
            repository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException e) {
            if (esElApodoTomado(e)) {
                throw new DatoInvalidoException(RegistrarJugadorUseCase.APODO_EN_USO);
            }
            throw e;
        }
    }

    /** Si entre las causas está la violación de unicidad del índice del apodo, como la informa Hibernate. */
    private static boolean esElApodoTomado(DataIntegrityViolationException e) {
        for (Throwable causa = e.getCause(); causa != null; causa = causa.getCause()) {
            if (causa instanceof ConstraintViolationException violacion) {
                return VIOLACION_DE_UNICIDAD.equals(violacion.getSQLState())
                        && INDICE_UNICO_DEL_APODO.equals(violacion.getConstraintName());
            }
        }
        return false;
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
