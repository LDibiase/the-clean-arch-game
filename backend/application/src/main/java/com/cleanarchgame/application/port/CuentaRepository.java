package com.cleanarchgame.application.port;

import com.cleanarchgame.domain.Cuenta;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: dónde se guardan las cuentas de los jugadores (apodo y hash de la contraseña). */
public interface CuentaRepository {

    Optional<Cuenta> buscar(UUID jugadorId);

    /** Busca por el apodo tal como se compara: {@link com.cleanarchgame.domain.Apodo#normalizar}. */
    Optional<Cuenta> buscarPorApodo(String apodoNormalizado);

    /** Crea la cuenta, o reemplaza la que tiene el mismo {@code jugadorId}. */
    void guardar(Cuenta cuenta);

    /**
     * Las cuentas cuyo apodo normalizado contiene el fragmento, ordenadas por ese apodo: salta las primeras
     * {@code desde} y devuelve hasta {@code cuantas}. Con {@code ""} entran todas.
     */
    List<Cuenta> buscarPorFragmento(String fragmentoNormalizado, int desde, int cuantas);
}
