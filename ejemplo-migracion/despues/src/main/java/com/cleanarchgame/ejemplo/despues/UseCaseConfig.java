package com.cleanarchgame.ejemplo.despues;

import com.cleanarchgame.ejemplo.despues.adapters.persistence.BoletinJdbcRepository;
import com.cleanarchgame.ejemplo.despues.application.CerrarBoletinUseCase;
import com.cleanarchgame.ejemplo.despues.application.port.BoletinRepository;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/** El único lugar que hace los new: enchufa el puerto a su adapter y arma el caso de uso, que no lleva anotaciones. */
@Configuration
public class UseCaseConfig {

    @Bean
    BoletinRepository boletinRepository(JdbcTemplate jdbcTemplate) {
        return new BoletinJdbcRepository(jdbcTemplate);
    }

    @Bean
    Clock reloj() {
        return Clock.systemDefaultZone();
    }

    @Bean
    CerrarBoletinUseCase cerrarBoletinUseCase(BoletinRepository boletines, Clock reloj) {
        return new CerrarBoletinUseCase(boletines, reloj);
    }
}
