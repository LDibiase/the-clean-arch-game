package com.cleanarchgame.adapters.web;

import com.cleanarchgame.application.ElegirCaminoUseCase;
import com.cleanarchgame.application.IniciarCombateUseCase;
import com.cleanarchgame.application.LanzarHechizoUseCase;
import com.cleanarchgame.application.vista.VistaPartida;
import com.cleanarchgame.application.vista.VistaRonda;
import com.cleanarchgame.domain.Camino;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rutas del combate. Traduce HTTP a casos de uso y nada más: las reglas viven en el dominio. Los ids del contenido son
 * cortos: un valor más largo que {@value Campos#LARGO_MAXIMO} no es un id, y no se busca ni se repite en un error.
 */
@RestController
public class CombateController {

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
    private final SesionResolver sesion;
    private final UseCaseTransaccional transaccion;

    public CombateController(IniciarCombateUseCase iniciar, LanzarHechizoUseCase lanzar,
            ElegirCaminoUseCase elegirCamino, SesionResolver sesion, UseCaseTransaccional transaccion) {
        this.iniciar = iniciar;
        this.lanzar = lanzar;
        this.elegirCamino = elegirCamino;
        this.sesion = sesion;
        this.transaccion = transaccion;
    }

    @PostMapping("/api/combates")
    public VistaPartida iniciar(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestBody IniciarRequest cuerpo) {
        UUID jugadorId = sesion.jugador(authorization);
        String enemigoId = Campos.noVacio(cuerpo.enemigoId(), "enemigoId");
        return transaccion.ejecutar(() -> iniciar.ejecutar(jugadorId, enemigoId));
    }

    /**
     * La partida se guarda y la ronda se anota en la misma transacción: si anotarla falla, la partida tampoco cambia,
     * y de dos lanzamientos simultáneos de la misma ronda queda uno solo.
     */
    @PostMapping("/api/combates/actual/hechizos")
    public VistaRonda lanzar(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestBody HechizoRequest cuerpo) {
        UUID jugadorId = sesion.jugador(authorization);
        int ronda = Campos.requerido(cuerpo.ronda(), "ronda");
        String hechizoId = Campos.noVacio(cuerpo.hechizoId(), "hechizoId");
        return transaccion.ejecutar(() -> lanzar.ejecutar(jugadorId, ronda, hechizoId));
    }

    @PostMapping("/api/combates/actual/camino")
    public VistaPartida elegirCamino(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestBody CaminoRequest cuerpo) {
        UUID jugadorId = sesion.jugador(authorization);
        Camino camino = parsearCamino(Campos.noVacio(cuerpo.camino(), "camino"));
        return transaccion.ejecutar(() -> elegirCamino.ejecutar(jugadorId, camino));
    }

    private static Camino parsearCamino(String valor) {
        try {
            return Camino.valueOf(valor);
        } catch (IllegalArgumentException e) {
            throw new DatosInvalidosException("Ese camino no existe: los caminos son ESTRANGULAR y REFACTOR_INTERNO");
        }
    }
}
