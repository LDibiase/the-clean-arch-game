package com.cleanarchgame.adapters.web;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuración del límite de pedidos por IP ({@code juego.limite} en {@code application.yml}, donde están los valores
 * por defecto y las variables de entorno de cada uno).
 *
 * @param habilitado si es {@code false}, no hay límite
 * @param cabeceraIp header de confianza con la IP del cliente que escribe el proxy de borde; vacío sin proxy
 * @param maximoDeIps cuántas IPs recuerda, como mucho, cada balde
 * @param general el balde de toda la API
 * @param registro el balde, más estricto, del registro de jugadores
 */
@ConfigurationProperties("juego.limite")
public record LimiteDePedidosProperties(boolean habilitado, String cabeceraIp, int maximoDeIps, Balde general,
        Balde registro) {

    /** Arranca con {@code rafaga} tokens y recarga {@code recarga} tokens por {@code periodo}. */
    public record Balde(int rafaga, int recarga, Duration periodo) {}
}
