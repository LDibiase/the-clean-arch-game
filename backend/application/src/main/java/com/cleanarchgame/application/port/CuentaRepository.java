package com.cleanarchgame.application.port;

import com.cleanarchgame.domain.Cuenta;
import com.cleanarchgame.domain.DatoInvalidoException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: dónde se guardan las cuentas de los jugadores (apodo y hash de la contraseña). */
public interface CuentaRepository {

    Optional<Cuenta> buscar(UUID jugadorId);

    /** Busca por el apodo tal como se compara: {@link com.cleanarchgame.domain.Apodo#normalizar}. */
    Optional<Cuenta> buscarPorApodo(String apodoNormalizado);

    /**
     * Crea la cuenta, o reemplaza la que tiene el mismo {@code jugadorId}.
     *
     * @throws DatoInvalidoException si el apodo ya es de otra cuenta, con el mensaje
     *     {@link com.cleanarchgame.application.RegistrarJugadorUseCase#APODO_EN_USO}: pasa cuando otro registro lo
     *     tomó después de que el caso de uso lo viera libre
     */
    void guardar(Cuenta cuenta) throws DatoInvalidoException;

    /**
     * Las cuentas cuyo apodo normalizado contiene el fragmento, ordenadas por ese apodo: salta las primeras
     * {@code desde} y devuelve hasta {@code cuantas}. Con {@code ""} entran todas.
     */
    List<Cuenta> buscarPorFragmento(String fragmentoNormalizado, int desde, int cuantas);
}
