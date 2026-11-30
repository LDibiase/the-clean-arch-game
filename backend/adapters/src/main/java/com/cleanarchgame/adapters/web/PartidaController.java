package com.cleanarchgame.adapters.web;

import com.cleanarchgame.application.BajarDeCalabozoUseCase;
import com.cleanarchgame.application.RegistrarJugadorUseCase;
import com.cleanarchgame.application.VerEstadisticasUseCase;
import com.cleanarchgame.application.VerPartidaUseCase;
import com.cleanarchgame.application.vista.VistaEstadisticas;
import com.cleanarchgame.application.vista.VistaPartida;
import com.cleanarchgame.application.vista.VistaSesion;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/** Rutas de jugador y partida. Traduce HTTP a casos de uso y nada más: las reglas viven en el dominio. */
@RestController
public class PartidaController {

    private static final String APODO_EN_USO = "Ese apodo ya está en uso. Probá con otro.";

    /** Cuerpo de {@code POST /api/jugadores}. */
    public record RegistroRequest(String apodo, String contrasena) {

        /** Sin la contraseña, para que se pueda loguear sin filtrarla. */
        @Override
        public String toString() {
            return "RegistroRequest[apodo=" + apodo + ", contrasena=***]";
        }
    }

    private final RegistrarJugadorUseCase registrar;
    private final VerPartidaUseCase ver;
    private final BajarDeCalabozoUseCase bajar;
    private final VerEstadisticasUseCase estadisticas;
    private final SesionResolver sesion;
    private final UseCaseTransaccional transaccion;

    public PartidaController(RegistrarJugadorUseCase registrar, VerPartidaUseCase ver, BajarDeCalabozoUseCase bajar,
            VerEstadisticasUseCase estadisticas, SesionResolver sesion, UseCaseTransaccional transaccion) {
        this.registrar = registrar;
        this.ver = ver;
        this.bajar = bajar;
        this.estadisticas = estadisticas;
        this.sesion = sesion;
        this.transaccion = transaccion;
    }

    /**
     * Crea la cuenta, la partida y la primera sesión, todo o nada. Si dos registros del mismo apodo llegan a la vez,
     * los dos lo ven libre y el segundo choca con el índice único de la base al guardar: para el jugador es lo mismo
     * que un apodo tomado.
     */
    @PostMapping("/api/jugadores")
    public VistaSesion registrar(@RequestBody RegistroRequest cuerpo) {
        String apodo = Campos.requerido(cuerpo.apodo(), "apodo");
        String contrasena = Campos.requerido(cuerpo.contrasena(), "contrasena");
        try {
            return transaccion.ejecutar(() -> registrar.ejecutar(apodo, contrasena));
        } catch (DataIntegrityViolationException e) {
            throw new DatosInvalidosException(APODO_EN_USO);
        }
    }

    @GetMapping("/api/partida")
    public VistaPartida ver(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        UUID jugadorId = sesion.jugador(authorization);
        return transaccion.ejecutar(() -> ver.ejecutar(jugadorId));
    }

    @PostMapping("/api/partida/bajar")
    public VistaPartida bajar(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        UUID jugadorId = sesion.jugador(authorization);
        return transaccion.ejecutar(() -> bajar.ejecutar(jugadorId));
    }

    @GetMapping("/api/partida/estadisticas")
    public VistaEstadisticas estadisticas(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        UUID jugadorId = sesion.jugador(authorization);
        return transaccion.ejecutar(() -> estadisticas.ejecutar(jugadorId));
    }
}
