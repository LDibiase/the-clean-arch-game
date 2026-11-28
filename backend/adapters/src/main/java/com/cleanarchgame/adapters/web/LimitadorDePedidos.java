package com.cleanarchgame.adapters.web;

import java.time.Clock;
import java.time.Duration;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Un token bucket por clave (la IP del cliente), en memoria. Cada balde arranca lleno con {@code rafaga} tokens, cada
 * pedido gasta uno, y se recarga de a {@code recarga} tokens por {@code periodo} sin pasar de la ráfaga. Un pedido
 * rechazado no gasta nada.
 *
 * <p>La memoria está acotada de dos maneras. Un balde que pasó sin usarse el tiempo de llenarse entero está lleno,
 * igual que uno nuevo: se olvida sin que cambie ningún resultado. Y si aun así hay {@code maximoDeClaves} baldes, se
 * olvida el que hace más tiempo que no se usa. Quien rote IPs (o direcciones IPv6) puede, como mucho, devolverle la
 * ráfaga a una IP que estuvo quieta mientras él llenaba el mapa; nunca hacerlo crecer.
 *
 * <p>Las cuentas son enteras: un token vale {@code periodo} en milisegundos, y cada milisegundo recarga {@code recarga}
 * de esas unidades. Así la espera que se le informa al cliente es exacta: pasado ese tiempo, el pedido entra.
 *
 * <p>Es seguro ante concurrencia con un solo lock alrededor de todo: con el tráfico de este juego no hay contención que
 * justifique algo más fino, y así es fácil ver que es correcto.
 */
public final class LimitadorDePedidos {

    /** Lo que pasó al pedir un token: si alcanzó y, si no, cuántos segundos faltan para el siguiente. */
    public record Consumo(boolean permitido, long segundosParaReintentar) {

        private static final Consumo PERMITIDO = new Consumo(true, 0);
    }

    private final long unidadesPorToken;
    private final long capacidad;
    private final long recargaPorMilisegundo;
    private final long milisegundosParaLlenarse;
    private final Clock reloj;
    private final LinkedHashMap<String, Balde> baldes;

    public LimitadorDePedidos(int rafaga, int recarga, Duration periodo, int maximoDeClaves, Clock reloj) {
        if (rafaga < 1 || recarga < 1 || maximoDeClaves < 1) {
            throw new IllegalArgumentException("La ráfaga, la recarga y el máximo de claves tienen que ser al menos 1");
        }
        if (periodo == null || periodo.toMillis() < 1) {
            throw new IllegalArgumentException("El período de recarga tiene que ser de al menos un milisegundo");
        }
        this.unidadesPorToken = periodo.toMillis();
        this.capacidad = Math.multiplyExact(rafaga, unidadesPorToken);
        this.recargaPorMilisegundo = recarga;
        this.milisegundosParaLlenarse = Math.ceilDiv(capacidad, recargaPorMilisegundo);
        this.reloj = reloj;
        // En orden de acceso: el primero es el que hace más tiempo que no se usa.
        this.baldes = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Balde> masViejo) {
                return size() > maximoDeClaves;
            }
        };
    }

    /** Gasta un token del balde de {@code clave}, si hay. */
    public synchronized Consumo consumir(String clave) {
        long ahora = reloj.millis();
        olvidarLosQueYaSeLlenaron(ahora);
        return baldes.computeIfAbsent(clave, c -> new Balde(ahora)).consumir(ahora);
    }

    synchronized int baldesEnMemoria() {
        return baldes.size();
    }

    /** Recorre desde el que hace más tiempo que no se usa y se detiene en el primero que todavía no se llenó. */
    private void olvidarLosQueYaSeLlenaron(long ahora) {
        Iterator<Balde> masViejos = baldes.values().iterator();
        while (masViejos.hasNext() && masViejos.next().yaSeLleno(ahora)) {
            masViejos.remove();
        }
    }

    /** Solo se toca con el lock del limitador tomado. */
    private final class Balde {

        private long unidades = capacidad;
        private long ultimoUso;

        Balde(long ahora) {
            this.ultimoUso = ahora;
        }

        Consumo consumir(long ahora) {
            recargar(ahora);
            if (unidades >= unidadesPorToken) {
                unidades -= unidadesPorToken;
                return Consumo.PERMITIDO;
            }
            long milisegundos = Math.ceilDiv(unidadesPorToken - unidades, recargaPorMilisegundo);
            return new Consumo(false, Math.max(1, Math.ceilDiv(milisegundos, 1000)));
        }

        /** Si el reloj volvió atrás, no recarga nada y sigue contando desde la hora nueva. */
        private void recargar(long ahora) {
            long transcurrido = Math.max(0, ahora - ultimoUso);
            unidades = transcurrido >= milisegundosParaLlenarse
                    ? capacidad
                    : Math.min(capacidad, unidades + transcurrido * recargaPorMilisegundo);
            ultimoUso = ahora;
        }

        boolean yaSeLleno(long ahora) {
            return ahora - ultimoUso >= milisegundosParaLlenarse;
        }
    }
}
