package com.cleanarchgame.bootstrap;

import com.cleanarchgame.adapters.azar.BarajadorAleatorio;
import com.cleanarchgame.adapters.contenido.CalabozoYamlRepository;
import com.cleanarchgame.application.BajarDeCalabozoUseCase;
import com.cleanarchgame.application.ElegirCaminoUseCase;
import com.cleanarchgame.application.IniciarCombateUseCase;
import com.cleanarchgame.application.LanzarHechizoUseCase;
import com.cleanarchgame.application.RegistrarJugadorUseCase;
import com.cleanarchgame.application.VerPartidaUseCase;
import com.cleanarchgame.application.port.CalabozoRepository;
import com.cleanarchgame.application.port.PartidaRepository;
import com.cleanarchgame.application.vista.VistaPartidaAssembler;
import com.cleanarchgame.domain.Barajador;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Aquí se hace el {@code new} de cada caso de uso con sus dependencias, que no llevan anotaciones de Spring, y se
 * enchufan a sus adapters los puertos que no se descubren solos: {@link CalabozoRepository} y {@link Barajador}.
 * {@link PartidaRepository} no está acá: lo implementa {@code PartidaJpaRepository}, que Spring encuentra por su
 * {@code @Repository} al escanear los adapters.
 */
@Configuration
public class UseCaseConfig {

    @Bean
    CalabozoRepository calabozoRepository() {
        return new CalabozoYamlRepository();
    }

    @Bean
    Barajador barajador() {
        return new BarajadorAleatorio();
    }

    @Bean
    VistaPartidaAssembler vistaPartidaAssembler(CalabozoRepository calabozos,
            @Value("${juego.repo-url}") String repoUrl) {
        return new VistaPartidaAssembler(calabozos, repoUrl);
    }

    @Bean
    RegistrarJugadorUseCase registrarJugadorUseCase(PartidaRepository partidas, VistaPartidaAssembler assembler) {
        return new RegistrarJugadorUseCase(partidas, assembler);
    }

    @Bean
    VerPartidaUseCase verPartidaUseCase(PartidaRepository partidas, VistaPartidaAssembler assembler) {
        return new VerPartidaUseCase(partidas, assembler);
    }

    @Bean
    IniciarCombateUseCase iniciarCombateUseCase(PartidaRepository partidas, CalabozoRepository calabozos,
            Barajador barajador, VistaPartidaAssembler assembler) {
        return new IniciarCombateUseCase(partidas, calabozos, barajador, assembler);
    }

    @Bean
    LanzarHechizoUseCase lanzarHechizoUseCase(PartidaRepository partidas, CalabozoRepository calabozos,
            Barajador barajador, VistaPartidaAssembler assembler) {
        return new LanzarHechizoUseCase(partidas, calabozos, barajador, assembler);
    }

    @Bean
    ElegirCaminoUseCase elegirCaminoUseCase(PartidaRepository partidas, CalabozoRepository calabozos,
            Barajador barajador, VistaPartidaAssembler assembler) {
        return new ElegirCaminoUseCase(partidas, calabozos, barajador, assembler);
    }

    @Bean
    BajarDeCalabozoUseCase bajarDeCalabozoUseCase(PartidaRepository partidas, CalabozoRepository calabozos,
            VistaPartidaAssembler assembler) {
        return new BajarDeCalabozoUseCase(partidas, calabozos, assembler);
    }
}
