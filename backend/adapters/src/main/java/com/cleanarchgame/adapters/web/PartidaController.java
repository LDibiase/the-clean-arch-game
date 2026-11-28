package com.cleanarchgame.adapters.web;

import com.cleanarchgame.application.BajarDeCalabozoUseCase;
import com.cleanarchgame.application.RegistrarJugadorUseCase;
import com.cleanarchgame.application.VerPartidaUseCase;
import com.cleanarchgame.application.vista.VistaPartida;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/** Rutas de jugador y partida. Traduce HTTP a casos de uso y nada más: las reglas viven en el dominio. */
@RestController
public class PartidaController {

    /** Cuerpo de {@code POST /api/jugadores}. */
    public record RegistroRequest(String apodo) {}

    private final RegistrarJugadorUseCase registrar;
    private final VerPartidaUseCase ver;
    private final BajarDeCalabozoUseCase bajar;
    private final JugadorIdResolver jugadorIdResolver;
    private final UseCaseTransaccional transaccion;

    public PartidaController(RegistrarJugadorUseCase registrar, VerPartidaUseCase ver, BajarDeCalabozoUseCase bajar,
            JugadorIdResolver jugadorIdResolver, UseCaseTransaccional transaccion) {
        this.registrar = registrar;
        this.ver = ver;
        this.bajar = bajar;
        this.jugadorIdResolver = jugadorIdResolver;
        this.transaccion = transaccion;
    }

    @PostMapping("/api/jugadores")
    public VistaPartida registrar(
            @RequestHeader(value = JugadorIdResolver.HEADER, required = false) String header,
            @RequestBody RegistroRequest cuerpo) {
        UUID jugadorId = jugadorIdResolver.resolver(header);
        if (cuerpo.apodo() == null) {
            throw new GlobalExceptionHandler.DatosInvalidosException("Falta el apodo");
        }
        return transaccion.ejecutar(() -> registrar.ejecutar(jugadorId, cuerpo.apodo()));
    }

    @GetMapping("/api/partida")
    public VistaPartida ver(@RequestHeader(value = JugadorIdResolver.HEADER, required = false) String header) {
        UUID jugadorId = jugadorIdResolver.resolver(header);
        return transaccion.ejecutar(() -> ver.ejecutar(jugadorId));
    }

    @PostMapping("/api/partida/bajar")
    public VistaPartida bajar(@RequestHeader(value = JugadorIdResolver.HEADER, required = false) String header) {
        UUID jugadorId = jugadorIdResolver.resolver(header);
        return transaccion.ejecutar(() -> bajar.ejecutar(jugadorId));
    }
}
