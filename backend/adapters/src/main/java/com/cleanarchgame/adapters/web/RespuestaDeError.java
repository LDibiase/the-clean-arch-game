package com.cleanarchgame.adapters.web;

import com.cleanarchgame.adapters.web.GlobalExceptionHandler.ErrorBody;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.MediaType;
import tools.jackson.databind.json.JsonMapper;

/**
 * Escribe un error con la forma de toda la API, {@code {"error": "...", "mensaje": "..."}}, desde un filter: los
 * filters corren antes de Spring MVC, donde {@link GlobalExceptionHandler} no llega.
 */
public class RespuestaDeError {

    private final JsonMapper json;

    public RespuestaDeError(JsonMapper json) {
        this.json = json;
    }

    public void escribir(HttpServletResponse respuesta, int estado, String codigo, String mensaje) throws IOException {
        byte[] cuerpo = json.writeValueAsBytes(new ErrorBody(codigo, mensaje));
        respuesta.setStatus(estado);
        respuesta.setContentType(MediaType.APPLICATION_JSON_VALUE);
        respuesta.setContentLength(cuerpo.length);
        respuesta.getOutputStream().write(cuerpo);
    }
}
