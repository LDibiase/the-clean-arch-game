package com.cleanarchgame.adapters.web;

import com.cleanarchgame.application.BuscarJugadoresUseCase;
import com.cleanarchgame.application.ReiniciarContrasenaUseCase;
import com.cleanarchgame.application.VerEstadisticasUseCase;
import com.cleanarchgame.application.vista.VistaEstadisticas;
import com.cleanarchgame.application.vista.VistaPaginaDeJugadores;
import java.math.BigInteger;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rutas del administrador: buscar jugadores, ver sus estadísticas y ponerles una contraseña nueva. Todas exigen la
 * sesión del administrador. Traduce HTTP a casos de uso y nada más.
 */
@RestController
public class AdminController {

    /**
     * La última página que se puede pedir: con {@value BuscarJugadoresUseCase#TAMANO_DE_PAGINA} por página son más
     * jugadores de los que el juego va a tener, y así la cuenta de cuántos saltear nunca desborda.
     */
    static final int PAGINA_MAXIMA = 10_000;

    /** Cuerpo de {@code POST /api/admin/jugadores/{id}/contrasena}. */
    public record ContrasenaRequest(String contrasena) {

        /** Sin la contraseña, para que se pueda loguear sin filtrarla. */
        @Override
        public String toString() {
            return "ContrasenaRequest[contrasena=***]";
        }
    }

    private final BuscarJugadoresUseCase buscarJugadores;
    private final VerEstadisticasUseCase verEstadisticas;
    private final ReiniciarContrasenaUseCase reiniciarContrasena;
    private final SesionResolver sesion;
    private final UseCaseTransaccional transaccion;

    public AdminController(BuscarJugadoresUseCase buscarJugadores, VerEstadisticasUseCase verEstadisticas,
            ReiniciarContrasenaUseCase reiniciarContrasena, SesionResolver sesion, UseCaseTransaccional transaccion) {
        this.buscarJugadores = buscarJugadores;
        this.verEstadisticas = verEstadisticas;
        this.reiniciarContrasena = reiniciarContrasena;
        this.sesion = sesion;
        this.transaccion = transaccion;
    }

    /**
     * Una página del listado, filtrado por un pedazo del apodo. Una página que falta, que no es un número o que es
     * negativa es la primera: así un link roto todavía muestra algo. Una más allá de {@value #PAGINA_MAXIMA} es un error.
     */
    @GetMapping("/api/admin/jugadores")
    public VistaPaginaDeJugadores buscar(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(name = "buscar", required = false) String buscar,
            @RequestParam(name = "pagina", required = false) String pagina) {
        sesion.admin(authorization);
        String fragmento = Campos.acotado(buscar, "buscar");
        int numero = pagina(pagina);
        return transaccion.ejecutar(() -> buscarJugadores.ejecutar(fragmento, numero));
    }

    @GetMapping("/api/admin/jugadores/{id}/estadisticas")
    public VistaEstadisticas estadisticas(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("id") String id) {
        sesion.admin(authorization);
        UUID jugadorId = jugadorId(id);
        return transaccion.ejecutar(() -> verEstadisticas.ejecutar(jugadorId));
    }

    /** Le pone una contraseña nueva al jugador y le cierra todas las sesiones. */
    @PostMapping("/api/admin/jugadores/{id}/contrasena")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reiniciarContrasena(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("id") String id,
            @RequestBody ContrasenaRequest cuerpo) {
        sesion.admin(authorization);
        UUID jugadorId = jugadorId(id);
        String contrasena = Campos.requerido(cuerpo.contrasena(), "contrasena");
        transaccion.ejecutar(() -> reiniciarContrasena.ejecutar(jugadorId, contrasena));
    }

    private static int pagina(String valor) {
        BigInteger numero;
        try {
            numero = new BigInteger(valor == null ? "" : valor.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
        if (numero.signum() < 0) {
            return 0;
        }
        if (numero.compareTo(BigInteger.valueOf(PAGINA_MAXIMA)) > 0) {
            throw new DatosInvalidosException("Esa página no existe");
        }
        return numero.intValue();
    }

    /** Solo la forma canónica de 36 caracteres: {@code UUID.fromString} acepta también formas laxas como "1-2-3-4-5". */
    private static UUID jugadorId(String valor) {
        try {
            UUID uuid = UUID.fromString(valor);
            if (uuid.toString().equalsIgnoreCase(valor)) {
                return uuid;
            }
        } catch (IllegalArgumentException e) {
            // cae al error de abajo
        }
        throw new DatosInvalidosException("Ese jugador no existe");
    }
}
