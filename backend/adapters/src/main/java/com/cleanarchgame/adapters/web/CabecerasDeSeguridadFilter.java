package com.cleanarchgame.adapters.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Cabeceras de seguridad en todas las respuestas, también en las de error y en las que cortan otros filters (413, 429,
 * CORS rechazado): se escriben antes de que siga la cadena, así ya están cuando cualquiera responda.
 *
 * <p>HSTS va solo si el pedido llegó por HTTPS: la RFC 6797 no permite mandarla por HTTP plano. En Railway el TLS
 * termina en el borde, que avisa con {@code X-Forwarded-Proto: https}; en local, por {@code http://localhost}, no va.
 * Un cliente que falsifique ese header por HTTP plano recibe una cabecera que su navegador tiene que ignorar.
 */
public class CabecerasDeSeguridadFilter extends OncePerRequestFilter {

    private static final String HSTS = "max-age=31536000; includeSubDomains";

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse respuesta, FilterChain cadena)
            throws ServletException, IOException {
        respuesta.setHeader("X-Content-Type-Options", "nosniff");
        respuesta.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        respuesta.setHeader("Referrer-Policy", "no-referrer");
        respuesta.setHeader("X-Frame-Options", "DENY");
        if (pedido.isSecure() || "https".equalsIgnoreCase(pedido.getHeader("X-Forwarded-Proto"))) {
            respuesta.setHeader("Strict-Transport-Security", HSTS);
        }
        cadena.doFilter(pedido, respuesta);
    }

    /** Si Tomcat redirige a su página de error, la respuesta nueva también las lleva. */
    @Override
    protected boolean shouldNotFilterErrorDispatch() {
        return false;
    }
}
