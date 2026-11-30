package com.cleanarchgame.adapters.web;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuración del límite de pedidos ({@code juego.limite} en {@code application.yml}, donde están los valores por
 * defecto y las variables de entorno de cada uno).
 *
 * @param habilitado si es {@code false}, no hay límite
 * @param headerIp header de confianza con la IP del cliente que escribe el proxy de borde; vacío sin proxy
 * @param maximoDeIps cuántas IPs recuerda, como mucho, cada balde por IP
 * @param general el balde por IP de toda la API
 * @param registro el balde por IP, más estricto, del registro de jugadores
 * @param registroGlobal el balde del registro de jugadores que comparten todas las IPs
 * @param login el balde por IP de los intentos de entrar
 * @param loginPorApodo los intentos fallidos de entrar con un mismo apodo, desde cualquier IP; recuerda tantos apodos
 *     como IPs cada balde por IP
 */
@ConfigurationProperties("juego.limite")
public record LimiteDePedidosProperties(boolean habilitado, String headerIp, int maximoDeIps, Balde general,
        Balde registro, Balde registroGlobal, Balde login, Balde loginPorApodo) {

    /** Arranca con {@code rafaga} tokens y recarga {@code recarga} tokens por {@code periodo}. */
    public record Balde(int rafaga, int recarga, Duration periodo) {}
}
