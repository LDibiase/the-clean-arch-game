package com.cleanarchgame.adapters.web;

import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Abre una única transacción alrededor de cada caso de uso, lecturas incluidas. Los casos de uso no conocen Spring:
 * la frontera transaccional la pone el adapter web, y el repository de persistencia la exige. El conflicto de versión
 * se detecta al confirmar, es decir, al salir de {@link #ejecutar}, donde lo traduce el
 * {@link GlobalExceptionHandler}.
 */
@Component
public class UseCaseTransaccional {

    private final TransactionTemplate transaccion;

    public UseCaseTransaccional(PlatformTransactionManager transactionManager) {
        this.transaccion = new TransactionTemplate(transactionManager);
    }

    public <T> T ejecutar(Supplier<T> casoDeUso) {
        return transaccion.execute(status -> casoDeUso.get());
    }

    /** Para un caso de uso que no devuelve nada. */
    public void ejecutar(Runnable casoDeUso) {
        transaccion.executeWithoutResult(status -> casoDeUso.run());
    }
}
