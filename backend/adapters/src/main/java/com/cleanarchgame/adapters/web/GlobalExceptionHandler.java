package com.cleanarchgame.adapters.web;

import com.cleanarchgame.adapters.web.LimiteDeLoginPorApodo.DemasiadosIntentosException;
import com.cleanarchgame.adapters.web.SesionResolver.ProhibidoException;
import com.cleanarchgame.application.CredencialesInvalidasException;
import com.cleanarchgame.application.NoEncontradoException;
import com.cleanarchgame.application.SesionInvalidaException;
import com.cleanarchgame.domain.DatoInvalidoException;
import com.cleanarchgame.domain.ReglaVioladaException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Traduce las excepciones a respuestas {@code {"error": "...", "mensaje": "..."}}. Vive fuera de la transacción, así
 * que ve también los fallos que ocurren al confirmarla (el conflicto de versión).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static final String MENSAJE_CONFLICTO =
            "La partida cambió mientras la modificabas. Recargá e intentá de nuevo.";

    /** Forma única de todos los errores de la API. */
    public record ErrorBody(String error, String mensaje) {}

    /** Sin token, con otro esquema, o con un token que no es el de una sesión abierta. */
    @ExceptionHandler(SesionInvalidaException.class)
    ResponseEntity<ErrorBody> sinSesion(SesionInvalidaException e) {
        return responder(HttpStatus.UNAUTHORIZED, "sin_sesion", e.getMessage());
    }

    /** El mensaje es el mismo para un apodo que no existe y para una contraseña mala. */
    @ExceptionHandler(CredencialesInvalidasException.class)
    ResponseEntity<ErrorBody> credencialesInvalidas(CredencialesInvalidasException e) {
        return responder(HttpStatus.UNAUTHORIZED, "credenciales_invalidas", e.getMessage());
    }

    @ExceptionHandler(ProhibidoException.class)
    ResponseEntity<ErrorBody> prohibido(ProhibidoException e) {
        return responder(HttpStatus.FORBIDDEN, "prohibido", e.getMessage());
    }

    /** Lo mismo que responde el límite de pedidos por IP: el front los trata igual. */
    @ExceptionHandler(DemasiadosIntentosException.class)
    ResponseEntity<ErrorBody> demasiadosIntentos(DemasiadosIntentosException e) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(e.segundosParaReintentar()))
                .body(new ErrorBody("demasiados_pedidos", e.getMessage()));
    }

    @ExceptionHandler(DatosInvalidosException.class)
    ResponseEntity<ErrorBody> datosInvalidos(DatosInvalidosException e) {
        return responder(HttpStatus.BAD_REQUEST, "datos_invalidos", e.getMessage());
    }

    /**
     * Solo el dato inválido del jugador (apodo) es un error del cliente. Cualquier otro
     * {@code IllegalArgumentException} es un bug y cae en el 500 con log.
     */
    @ExceptionHandler(DatoInvalidoException.class)
    ResponseEntity<ErrorBody> datoInvalido(DatoInvalidoException e) {
        return responder(HttpStatus.BAD_REQUEST, "datos_invalidos", e.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ErrorBody> cuerpoIlegible(HttpMessageNotReadableException e) {
        return responder(HttpStatus.BAD_REQUEST, "datos_invalidos", "El cuerpo de la petición no es un JSON válido");
    }

    @ExceptionHandler(NoEncontradoException.class)
    ResponseEntity<ErrorBody> noEncontrado(NoEncontradoException e) {
        return responder(HttpStatus.NOT_FOUND, "no_encontrado", e.getMessage());
    }

    @ExceptionHandler(ReglaVioladaException.class)
    ResponseEntity<ErrorBody> reglaViolada(ReglaVioladaException e) {
        return responder(HttpStatus.CONFLICT, "regla_violada", e.getMessage());
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ResponseEntity<ErrorBody> conflictoDeVersion(ObjectOptimisticLockingFailureException e) {
        return responder(HttpStatus.CONFLICT, "conflicto", MENSAJE_CONFLICTO);
    }

    /**
     * Dos escrituras simultáneas chocan en una restricción de la base, como dos lanzamientos de la misma ronda desde
     * dos dispositivos. El registro de un apodo que otro registro tomó a la vez no llega acá: el repository de
     * cuentas lo traduce antes a un {@link DatoInvalidoException}.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ErrorBody> conflictoDeIntegridad(DataIntegrityViolationException e) {
        return responder(HttpStatus.CONFLICT, "conflicto", MENSAJE_CONFLICTO);
    }

    /** Errores que Spring MVC ya clasificó (ruta inexistente, método o tipo de contenido no admitido). */
    private ResponseEntity<ErrorBody> errorDeSpring(ErrorResponse e) {
        HttpStatusCode status = e.getStatusCode();
        if (status.value() == 404) {
            return responder(status, "no_encontrado", "No existe esa ruta");
        }
        if (status.value() == 405) {
            return responder(status, "metodo_no_permitido", "Ese método no está permitido en esta ruta");
        }
        return responder(status, "datos_invalidos", "La petición no es válida");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ErrorBody> inesperado(Exception e) {
        if (e instanceof ErrorResponse deSpring && !deSpring.getStatusCode().is5xxServerError()) {
            return errorDeSpring(deSpring);
        }
        LOG.error("Error inesperado", e);
        return responder(HttpStatus.INTERNAL_SERVER_ERROR, "error_interno",
                "Ocurrió un error inesperado. Intentá de nuevo más tarde.");
    }

    private static ResponseEntity<ErrorBody> responder(HttpStatusCode status, String codigo, String mensaje) {
        return ResponseEntity.status(status).body(new ErrorBody(codigo, mensaje));
    }
}
