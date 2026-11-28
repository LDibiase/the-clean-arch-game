package com.cleanarchgame.bootstrap;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Punto de arranque y única pieza que conoce todos los módulos. Los adapters viven en otro paquete raíz, así que se
 * indican de forma explícita.
 */
@SpringBootApplication
@ComponentScan(basePackages = { "com.cleanarchgame.bootstrap", "com.cleanarchgame.adapters" })
@EntityScan("com.cleanarchgame.adapters.persistence")
@EnableJpaRepositories("com.cleanarchgame.adapters.persistence")
public class CleanArchGameApplication {

    public static void main(String[] args) {
        SpringApplication.run(CleanArchGameApplication.class, args);
    }
}
