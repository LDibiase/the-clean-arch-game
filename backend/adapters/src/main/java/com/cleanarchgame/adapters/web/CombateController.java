package com.cleanarchgame.adapters.web;

import com.cleanarchgame.application.ElegirCaminoUseCase;
import com.cleanarchgame.application.IniciarCombateUseCase;
import com.cleanarchgame.application.LanzarHechizoUseCase;
import com.cleanarchgame.application.vista.VistaPartida;
import com.cleanarchgame.application.vista.VistaRonda;
import com.cleanarchgame.domain.Camino;
import java.util.UUID;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/** Rutas del combate. Traduce HTTP a casos de uso y nada más: las reglas viven en el dominio. */
@RestController
public class CombateController {

    /** Los ids del contenido son cortos: un valor más largo no es un id, y no se busca ni se repite en un error. */
    private static final int LARGO_MAXIMO_DE_ID = 100;

    /** Cuerpo de {@code POST /api/combates}. */
    public record IniciarRequest(String enemigoId) {}

    /**
     * Cuerpo de {@code POST /api/combates/actual/hechizos}. {@code ronda} es la del combate que el jugador tenía a la
     * vista; es {@code Integer} para distinguir "falta" de 0.
     */
    public record HechizoRequest(Integer ronda, String hechizoId) {}

    /** Cuerpo de {@code POST /api/combates/actual/camino}. */
    public record CaminoRequest(String camino) {}

    private final IniciarCombateUseCase iniciar;
    private final LanzarHechizoUseCase lanzar;
    private final ElegirCaminoUseCase elegirCamino;
    private final JugadorIdResolver jugadorIdResolver;
    private final UseCaseTransaccional transaccion;

    public CombateController(IniciarCombateUseCase iniciar, LanzarHechizoUseCase lanzar,
            ElegirCaminoUseCase elegirCamino, JugadorIdResolver jugadorIdResolver, UseCaseTransaccional transaccion) {
        this.iniciar = iniciar;
        this.lanzar = lanzar;
        this.elegirCamino = elegirCamino;
        this.jugadorIdResolver = jugadorIdResolver;
        this.transaccion = transaccion;
    }

    @PostMapping("/api/combates")
    public VistaPartida iniciar(
            @RequestHeader(value = JugadorIdResolver.HEADER, required = false) String header,
            @RequestBody IniciarRequest cuerpo) {
        UUID jugadorId = jugadorIdResolver.resolver(header);
        String enemigoId = requerido(cuerpo.enemigoId(), "enemigoId");
        return transaccion.ejecutar(() -> iniciar.ejecutar(jugadorId, enemigoId));
    }

    @PostMapping("/api/combates/actual/hechizos")
    public VistaRonda lanzar(
            @RequestHeader(value = JugadorIdResolver.HEADER, required = false) String header,
            @RequestBody HechizoRequest cuerpo) {
        UUID jugadorId = jugadorIdResolver.resolver(header);
        int ronda = requerido(cuerpo.ronda(), "ronda");
        String hechizoId = requerido(cuerpo.hechizoId(), "hechizoId");
        return transaccion.ejecutar(() -> lanzar.ejecutar(jugadorId, ronda, hechizoId));
    }

    @PostMapping("/api/combates/actual/camino")
    public VistaPartida elegirCamino(
            @RequestHeader(value = JugadorIdResolver.HEADER, required = false) String header,
            @RequestBody CaminoRequest cuerpo) {
        UUID jugadorId = jugadorIdResolver.resolver(header);
        Camino camino = parsearCamino(requerido(cuerpo.camino(), "camino"));
        return transaccion.ejecutar(() -> elegirCamino.ejecutar(jugadorId, camino));
    }

    private static String requerido(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new DatosInvalidosException("Falta el campo " + campo);
        }
        if (valor.length() > LARGO_MAXIMO_DE_ID) {
            throw new DatosInvalidosException("El campo " + campo + " es demasiado largo");
        }
        return valor;
    }

    private static int requerido(Integer valor, String campo) {
        if (valor == null) {
            throw new DatosInvalidosException("Falta el campo " + campo);
        }
        return valor;
    }

    private static Camino parsearCamino(String valor) {
        try {
            return Camino.valueOf(valor);
        } catch (IllegalArgumentException e) {
            throw new DatosInvalidosException("Ese camino no existe: los caminos son ESTRANGULAR y REFACTOR_INTERNO");
        }
    }
}
