package com.cleanarchgame.bootstrap;

import com.cleanarchgame.adapters.web.UseCaseTransaccional;
import com.cleanarchgame.application.PrepararAdminUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Una vez, al arrancar: corre {@link PrepararAdminUseCase} en una transacción, como cualquier caso de uso, y si una
 * cuenta de jugador tiene el apodo del administrador lo avisa en el log, nombrando solo el apodo.
 */
@Component
class AdminAlArrancar implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(AdminAlArrancar.class);

    private final PrepararAdminUseCase preparar;
    private final UseCaseTransaccional transaccion;

    AdminAlArrancar(PrepararAdminUseCase preparar, UseCaseTransaccional transaccion) {
        this.preparar = preparar;
        this.transaccion = transaccion;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        transaccion.ejecutar(preparar::ejecutar).ifPresent(apodo -> LOG.warn(
                "La cuenta de jugador {} no puede entrar mientras su apodo sea el del administrador.", apodo));
    }
}
