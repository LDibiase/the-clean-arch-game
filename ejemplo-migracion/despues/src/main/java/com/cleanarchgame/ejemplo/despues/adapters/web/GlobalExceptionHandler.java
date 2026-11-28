package com.cleanarchgame.ejemplo.despues.adapters.web;

import com.cleanarchgame.ejemplo.despues.application.AlumnoInexistenteException;
import com.cleanarchgame.ejemplo.despues.domain.BoletinYaCerradoException;
import com.cleanarchgame.ejemplo.despues.domain.FaltanNotasException;
import com.cleanarchgame.ejemplo.despues.domain.PeriodoInvalidoException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * El dominio y el caso de uso dicen qué regla se rompió; acá se decide qué status HTTP le corresponde. Todas las
 * respuestas de error tienen la forma {@code {"error": "...", "mensaje": "..."}}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    public record ErrorBody(String error, String mensaje) {}

    @ExceptionHandler(PeriodoInvalidoException.class)
    ResponseEntity<ErrorBody> periodoInvalido(PeriodoInvalidoException e) {
        return responder(HttpStatus.BAD_REQUEST, "periodo_invalido", e);
    }

    @ExceptionHandler(AlumnoInexistenteException.class)
    ResponseEntity<ErrorBody> alumnoInexistente(AlumnoInexistenteException e) {
        return responder(HttpStatus.NOT_FOUND, "alumno_inexistente", e);
    }

    @ExceptionHandler(BoletinYaCerradoException.class)
    ResponseEntity<ErrorBody> boletinCerrado(BoletinYaCerradoException e) {
        return responder(HttpStatus.CONFLICT, "boletin_cerrado", e);
    }

    @ExceptionHandler(FaltanNotasException.class)
    ResponseEntity<ErrorBody> faltanNotas(FaltanNotasException e) {
        return responder(HttpStatus.CONFLICT, "faltan_notas", e);
    }

    private static ResponseEntity<ErrorBody> responder(HttpStatus status, String error, RuntimeException e) {
        return ResponseEntity.status(status).body(new ErrorBody(error, e.getMessage()));
    }
}
