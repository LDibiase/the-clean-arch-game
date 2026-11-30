package com.cleanarchgame.bootstrap;

import com.cleanarchgame.adapters.azar.BarajadorAleatorio;
import com.cleanarchgame.adapters.contenido.CalabozoYamlRepository;
import com.cleanarchgame.adapters.seguridad.GeneradorDeTokensSeguro;
import com.cleanarchgame.adapters.seguridad.HasheadorBcrypt;
import com.cleanarchgame.adapters.web.AdminProperties;
import com.cleanarchgame.application.BajarDeCalabozoUseCase;
import com.cleanarchgame.application.BuscarJugadoresUseCase;
import com.cleanarchgame.application.CerrarSesionUseCase;
import com.cleanarchgame.application.CredencialesDeAdmin;
import com.cleanarchgame.application.ElegirCaminoUseCase;
import com.cleanarchgame.application.IniciarCombateUseCase;
import com.cleanarchgame.application.IniciarSesionUseCase;
import com.cleanarchgame.application.LanzarHechizoUseCase;
import com.cleanarchgame.application.PrepararAdminUseCase;
import com.cleanarchgame.application.RegistrarJugadorUseCase;
import com.cleanarchgame.application.ReiniciarContrasenaUseCase;
import com.cleanarchgame.application.ResolverSesionUseCase;
import com.cleanarchgame.application.VerEstadisticasUseCase;
import com.cleanarchgame.application.VerPartidaUseCase;
import com.cleanarchgame.application.port.CalabozoRepository;
import com.cleanarchgame.application.port.CuentaRepository;
import com.cleanarchgame.application.port.GeneradorDeTokens;
import com.cleanarchgame.application.port.HasheadorDeContrasenas;
import com.cleanarchgame.application.port.PartidaRepository;
import com.cleanarchgame.application.port.RegistroDeRondas;
import com.cleanarchgame.application.port.SesionRepository;
import com.cleanarchgame.application.vista.VistaPartidaAssembler;
import com.cleanarchgame.domain.Barajador;
import java.time.Clock;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Aquí se hace el {@code new} de cada caso de uso con sus dependencias, que no llevan anotaciones de Spring, y se
 * enchufan a sus adapters los puertos que no se descubren solos: el contenido, el barajador, el hash de contraseñas y
 * los tokens, además del reloj. Los repositories de Postgres ({@link PartidaRepository}, {@link CuentaRepository},
 * {@link SesionRepository} y {@link RegistroDeRondas}) no están acá: Spring los encuentra por su {@code @Repository}
 * al escanear los adapters.
 */
@Configuration
@EnableConfigurationProperties(AdminProperties.class)
public class UseCaseConfig {

    @Bean
    Clock reloj() {
        return Clock.systemUTC();
    }

    @Bean
    CalabozoRepository calabozoRepository() {
        return new CalabozoYamlRepository();
    }

    @Bean
    Barajador barajador() {
        return new BarajadorAleatorio();
    }

    @Bean
    HasheadorDeContrasenas hasheadorDeContrasenas() {
        return new HasheadorBcrypt();
    }

    @Bean
    GeneradorDeTokens generadorDeTokens() {
        return new GeneradorDeTokensSeguro();
    }

    /**
     * El administrador de la configuración, o {@code null} si no hay uno válido (el motivo queda en el log al arrancar).
     * Quien lo necesita lo pide como {@code Optional<CredencialesDeAdmin>}, que con un bean {@code null} llega vacío. Un
     * bean de tipo {@code Optional} no serviría: para resolver un {@code Optional<X>}, Spring busca un bean de tipo
     * {@code X}.
     */
    @Bean
    CredencialesDeAdmin credencialesDeAdmin(AdminProperties admin) {
        return admin.credenciales().orElse(null);
    }

    @Bean
    VistaPartidaAssembler vistaPartidaAssembler(CalabozoRepository calabozos,
            @Value("${juego.repo-url}") String repoUrl) {
        return new VistaPartidaAssembler(calabozos, repoUrl);
    }

    @Bean
    RegistrarJugadorUseCase registrarJugadorUseCase(CuentaRepository cuentas, PartidaRepository partidas,
            SesionRepository sesiones, HasheadorDeContrasenas hasheador, GeneradorDeTokens tokens,
            Optional<CredencialesDeAdmin> admin, Clock reloj, VistaPartidaAssembler assembler) {
        return new RegistrarJugadorUseCase(cuentas, partidas, sesiones, hasheador, tokens, admin, reloj, assembler);
    }

    @Bean
    IniciarSesionUseCase iniciarSesionUseCase(CuentaRepository cuentas, PartidaRepository partidas,
            SesionRepository sesiones, HasheadorDeContrasenas hasheador, GeneradorDeTokens tokens,
            Optional<CredencialesDeAdmin> admin, Clock reloj, VistaPartidaAssembler assembler) {
        return new IniciarSesionUseCase(cuentas, partidas, sesiones, hasheador, tokens, admin, reloj, assembler);
    }

    @Bean
    ResolverSesionUseCase resolverSesionUseCase(SesionRepository sesiones, GeneradorDeTokens tokens,
            Optional<CredencialesDeAdmin> admin, Clock reloj) {
        return new ResolverSesionUseCase(sesiones, tokens, admin, reloj);
    }

    @Bean
    CerrarSesionUseCase cerrarSesionUseCase(SesionRepository sesiones, GeneradorDeTokens tokens) {
        return new CerrarSesionUseCase(sesiones, tokens);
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
            Barajador barajador, VistaPartidaAssembler assembler, RegistroDeRondas registro, Clock reloj) {
        return new LanzarHechizoUseCase(partidas, calabozos, barajador, assembler, registro, reloj);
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

    @Bean
    VerEstadisticasUseCase verEstadisticasUseCase(CuentaRepository cuentas, PartidaRepository partidas,
            RegistroDeRondas rondas, CalabozoRepository calabozos) {
        return new VerEstadisticasUseCase(cuentas, partidas, rondas, calabozos);
    }

    @Bean
    BuscarJugadoresUseCase buscarJugadoresUseCase(CuentaRepository cuentas, PartidaRepository partidas,
            RegistroDeRondas rondas, CalabozoRepository calabozos) {
        return new BuscarJugadoresUseCase(cuentas, partidas, rondas, calabozos);
    }

    @Bean
    ReiniciarContrasenaUseCase reiniciarContrasenaUseCase(CuentaRepository cuentas, SesionRepository sesiones,
            HasheadorDeContrasenas hasheador) {
        return new ReiniciarContrasenaUseCase(cuentas, sesiones, hasheador);
    }

    /** Lo corre {@link AdminAlArrancar}, una vez, cuando arranca el servidor. */
    @Bean
    PrepararAdminUseCase prepararAdminUseCase(SesionRepository sesiones, CuentaRepository cuentas,
            Optional<CredencialesDeAdmin> admin) {
        return new PrepararAdminUseCase(sesiones, cuentas, admin);
    }
}
