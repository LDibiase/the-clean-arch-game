package com.cleanarchgame.adapters.web;

/**
 * El cuerpo de la petición no trae un campo, o trae un valor que no existe o que no puede ser un id. La lanzan los
 * controllers antes de llamar a un caso de uso, y {@link GlobalExceptionHandler} la traduce a un 400.
 */
public class DatosInvalidosException extends RuntimeException {

    public DatosInvalidosException(String mensaje) {
        super(mensaje);
    }
}
