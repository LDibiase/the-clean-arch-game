package com.cleanarchgame.adapters.web;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Solo los orígenes configurados (el front) pueden llamar a la API desde un navegador. Lo aplica un filter, no Spring
 * MVC, para que también los errores que cortan antes (413, 429) lleguen con permiso y el front pueda leerlos: ver
 * {@link FiltrosHttpConfig}.
 */
@Configuration
public class CorsConfig {

    /** Lo que el navegador puede cachear la respuesta a una preflight, en segundos. */
    private static final long CACHE_DE_PREFLIGHT = 1800;

    @Bean
    CorsConfigurationSource origenesPermitidos(@Value("${juego.cors.origenes}") String[] origenes) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(List.of(origenes));
        cors.setAllowedMethods(List.of("GET", "POST", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of(HttpHeaders.CONTENT_TYPE, HttpHeaders.AUTHORIZATION));
        // Retry-After no es un header que el navegador deje leer por defecto, y el 429 lo trae.
        cors.setExposedHeaders(List.of(HttpHeaders.RETRY_AFTER));
        cors.setMaxAge(CACHE_DE_PREFLIGHT);
        UrlBasedCorsConfigurationSource fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration("/api/**", cors);
        return fuente;
    }
}
