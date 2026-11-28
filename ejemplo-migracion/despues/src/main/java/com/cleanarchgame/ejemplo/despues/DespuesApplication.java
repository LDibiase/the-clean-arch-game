package com.cleanarchgame.ejemplo.despues;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Arranca la aplicación. Spring encuentra los adapters web y UseCaseConfig; el dominio y los casos de uso no
 * tienen nada que Spring pueda escanear.
 */
@SpringBootApplication
public class DespuesApplication {

    public static void main(String[] args) {
        SpringApplication.run(DespuesApplication.class, args);
    }
}
