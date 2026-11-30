package com.cleanarchgame.adapters.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cleanarchgame.adapters.web.LimitadorDePedidos.Consumo;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class LimitadorDePedidosTest {

    private static final String IP = "203.0.113.7";

    private final RelojManual reloj = new RelojManual();

    @Test
    void deja_pasar_la_rafaga_entera_y_rechaza_el_siguiente() {
        LimitadorDePedidos limitador = limitador(3, 3, Duration.ofMinutes(1));

        for (int i = 0; i < 3; i++) {
            assertThat(limitador.consumir(IP).permitido()).as("pedido %d", i + 1).isTrue();
        }
        Consumo cuarto = limitador.consumir(IP);

        assertThat(cuarto.permitido()).isFalse();
        // 3 tokens por minuto: uno cada 20 segundos.
        assertThat(cuarto.segundosParaReintentar()).isEqualTo(20);
    }

    @Test
    void pasado_el_tiempo_que_dice_vuelve_a_dejar_pasar_y_no_antes() {
        LimitadorDePedidos limitador = limitador(3, 3, Duration.ofMinutes(1));
        gastarTodo(limitador, IP, 3);

        reloj.avanzar(Duration.ofSeconds(19));
        Consumo antes = limitador.consumir(IP);
        assertThat(antes.permitido()).isFalse();
        assertThat(antes.segundosParaReintentar()).isEqualTo(1);

        reloj.avanzar(Duration.ofSeconds(1));
        assertThat(limitador.consumir(IP).permitido()).isTrue();
        assertThat(limitador.consumir(IP).permitido()).isFalse();
    }

    @Test
    void la_recarga_no_pasa_de_la_rafaga() {
        LimitadorDePedidos limitador = limitador(2, 60, Duration.ofMinutes(1));
        gastarTodo(limitador, IP, 2);

        reloj.avanzar(Duration.ofHours(5));

        assertThat(limitador.consumir(IP).permitido()).isTrue();
        assertThat(limitador.consumir(IP).permitido()).isTrue();
        assertThat(limitador.consumir(IP).permitido()).isFalse();
    }

    @Test
    void la_espera_nunca_es_menos_de_un_segundo() {
        // 1000 tokens por segundo: el siguiente llega en un milisegundo, pero Retry-After se dice en segundos enteros.
        LimitadorDePedidos limitador = limitador(1, 1000, Duration.ofSeconds(1));
        limitador.consumir(IP);

        Consumo rechazado = limitador.consumir(IP);

        assertThat(rechazado.permitido()).isFalse();
        assertThat(rechazado.segundosParaReintentar()).isEqualTo(1);
    }

    @Test
    void la_espera_se_redondea_para_arriba() {
        // 20 por hora: uno cada 180 segundos, y a los 179,5 todavía falta medio segundo.
        LimitadorDePedidos limitador = limitador(1, 20, Duration.ofHours(1));
        limitador.consumir(IP);
        reloj.avanzar(Duration.ofMillis(179_500));

        assertThat(limitador.consumir(IP).segundosParaReintentar()).isEqualTo(1);
    }

    @Test
    void cada_ip_tiene_su_propio_balde() {
        LimitadorDePedidos limitador = limitador(1, 1, Duration.ofMinutes(1));

        assertThat(limitador.consumir("198.51.100.1").permitido()).isTrue();
        assertThat(limitador.consumir("198.51.100.1").permitido()).isFalse();
        assertThat(limitador.consumir("198.51.100.2").permitido()).isTrue();
    }

    @Test
    void un_pedido_rechazado_no_gasta_un_token() {
        LimitadorDePedidos limitador = limitador(1, 1, Duration.ofMinutes(1));
        limitador.consumir(IP);
        for (int i = 0; i < 50; i++) {
            limitador.consumir(IP);
        }

        reloj.avanzar(Duration.ofMinutes(1));

        assertThat(limitador.consumir(IP).permitido()).isTrue();
    }

    @Test
    void si_el_reloj_vuelve_atras_no_se_rompe_ni_regala_tokens() {
        LimitadorDePedidos limitador = limitador(2, 2, Duration.ofMinutes(1));
        gastarTodo(limitador, IP, 2);

        reloj.avanzar(Duration.ofMinutes(-10));
        Consumo rechazado = limitador.consumir(IP);

        assertThat(rechazado.permitido()).isFalse();
        assertThat(rechazado.segundosParaReintentar()).isPositive();
        reloj.avanzar(Duration.ofSeconds(30));
        assertThat(limitador.consumir(IP).permitido()).isTrue();
    }

    // ---------------------------------------------------------------- memoria acotada

    @Test
    void un_balde_que_ya_se_lleno_se_olvida() {
        LimitadorDePedidos limitador = limitador(4, 4, Duration.ofMinutes(1));
        limitador.consumir("198.51.100.1");
        limitador.consumir("198.51.100.2");
        assertThat(limitador.baldesEnMemoria()).isEqualTo(2);

        // En un minuto los dos se llenan de nuevo: olvidarlos no cambia nada.
        reloj.avanzar(Duration.ofMinutes(1));
        limitador.consumir("198.51.100.3");

        assertThat(limitador.baldesEnMemoria()).isEqualTo(1);
    }

    @Test
    void un_balde_que_todavia_no_se_lleno_no_se_olvida() {
        LimitadorDePedidos limitador = limitador(4, 4, Duration.ofMinutes(1));
        gastarTodo(limitador, IP, 4);

        reloj.avanzar(Duration.ofSeconds(59));
        limitador.consumir("198.51.100.3");

        assertThat(limitador.baldesEnMemoria()).isEqualTo(2);
        // Y conserva lo que gastó: en 59 segundos recargó 3 de 4.
        gastarTodo(limitador, IP, 3);
        assertThat(limitador.consumir(IP).permitido()).isFalse();
    }

    @Test
    void con_muchas_ips_distintas_el_mapa_no_pasa_del_tope_y_se_olvida_la_que_hace_mas_que_no_se_usa() {
        LimitadorDePedidos limitador = new LimitadorDePedidos(1, 1, Duration.ofHours(1), 100, reloj);
        limitador.consumir(IP);

        for (int i = 0; i < 10_000; i++) {
            limitador.consumir("ip-" + i);
            if (i % 50 == 0) {
                // La IP que sigue jugando no es la que se olvida.
                assertThat(limitador.consumir(IP).permitido()).isFalse();
            }
        }

        assertThat(limitador.baldesEnMemoria()).isEqualTo(100);
        assertThat(limitador.consumir(IP).permitido()).isFalse();
        // "ip-0" hace rato que no pide: se olvidó y vuelve con el balde lleno.
        assertThat(limitador.consumir("ip-0").permitido()).isTrue();
    }

    @Test
    void quien_rota_una_ip_mas_que_el_tope_encuentra_cada_balde_lleno_y_el_limite_por_ip_no_lo_acota() {
        // Lo que el límite por IP no puede hacer, y por eso el registro tiene además un balde global: con 4 IPs y lugar
        // para 3, cada IP vuelve cuando su balde ya se olvidó, y cada pedido entra.
        LimitadorDePedidos limitador = new LimitadorDePedidos(1, 1, Duration.ofHours(1), 3, reloj);
        List<String> ips = List.of("198.51.100.1", "198.51.100.2", "198.51.100.3", "198.51.100.4");

        int permitidos = 0;
        for (int vuelta = 0; vuelta < 10; vuelta++) {
            for (String ip : ips) {
                if (limitador.consumir(ip).permitido()) {
                    permitidos++;
                }
            }
        }

        assertThat(permitidos).isEqualTo(40);
        assertThat(limitador.baldesEnMemoria()).isEqualTo(3);
    }

    // ---------------------------------------------------------------- consultar sin gastar

    @Test
    void consultar_dice_lo_que_diria_consumir_sin_gastar_nada() {
        LimitadorDePedidos limitador = limitador(2, 3, Duration.ofMinutes(1));

        for (int i = 0; i < 10; i++) {
            assertThat(limitador.consultar(IP).permitido()).isTrue();
        }
        gastarTodo(limitador, IP, 2);
        Consumo consultado = limitador.consultar(IP);

        assertThat(consultado).isEqualTo(limitador.consumir(IP));
        assertThat(consultado.permitido()).isFalse();
        assertThat(consultado.segundosParaReintentar()).isEqualTo(20);
        reloj.avanzar(Duration.ofSeconds(20));
        assertThat(limitador.consultar(IP).permitido()).isTrue();
        assertThat(limitador.consumir(IP).permitido()).isTrue();
    }

    @Test
    void consultar_una_ip_nueva_no_la_guarda() {
        LimitadorDePedidos limitador = limitador(1, 1, Duration.ofMinutes(1));

        assertThat(limitador.consultar(IP).permitido()).isTrue();

        assertThat(limitador.baldesEnMemoria()).isZero();
    }

    // ---------------------------------------------------------------- devolver

    @Test
    void devolver_lo_que_se_consumio_deja_el_balde_como_estaba() {
        LimitadorDePedidos limitador = limitador(2, 1, Duration.ofHours(1));
        limitador.consumir(IP);

        limitador.devolver(IP);

        gastarTodo(limitador, IP, 2);
        assertThat(limitador.consumir(IP).permitido()).isFalse();
    }

    @Test
    void devolver_a_un_balde_lleno_no_pasa_de_la_rafaga() {
        LimitadorDePedidos limitador = limitador(2, 1, Duration.ofHours(1));
        limitador.consumir(IP);
        limitador.devolver(IP);

        limitador.devolver(IP);
        limitador.devolver(IP);

        gastarTodo(limitador, IP, 2);
        assertThat(limitador.consumir(IP).permitido()).isFalse();
    }

    @Test
    void devolver_suma_un_token_a_lo_que_ya_se_recargo() {
        LimitadorDePedidos limitador = limitador(2, 1, Duration.ofHours(1));
        gastarTodo(limitador, IP, 2);
        reloj.avanzar(Duration.ofMinutes(30));

        limitador.devolver(IP);

        // Medio token recargado más el devuelto: alcanza para uno, y al siguiente le falta media hora.
        assertThat(limitador.consumir(IP).permitido()).isTrue();
        Consumo siguiente = limitador.consumir(IP);
        assertThat(siguiente.permitido()).isFalse();
        assertThat(siguiente.segundosParaReintentar()).isEqualTo(1800);
    }

    @Test
    void devolver_a_una_clave_que_no_tiene_balde_no_hace_nada_ni_la_guarda() {
        LimitadorDePedidos limitador = limitador(1, 1, Duration.ofMinutes(1));

        limitador.devolver(IP);

        assertThat(limitador.baldesEnMemoria()).isZero();
        gastarTodo(limitador, IP, 1);
        assertThat(limitador.consumir(IP).permitido()).isFalse();
    }

    // ---------------------------------------------------------------- concurrencia

    @Test
    void con_pedidos_simultaneos_no_deja_pasar_mas_que_la_rafaga_aunque_otras_ips_desalojen_baldes() throws Exception {
        // Con lugar para 64 baldes y 4000 IPs de paso, el desalojo ocurre todo el tiempo y en paralelo. La IP medida
        // no se desaloja nunca: cada hilo la usa entre IP e IP de paso, así que entre dos usos suyos entran, como
        // mucho, tantas IPs nuevas como hilos hay.
        LimitadorDePedidos limitador = new LimitadorDePedidos(1_000, 1, Duration.ofHours(1), 64, reloj);
        int hilos = 16;
        int pedidosPorHilo = 250;
        ExecutorService pool = Executors.newFixedThreadPool(hilos);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            List<Future<Integer>> permitidos = new ArrayList<>();
            for (int h = 0; h < hilos; h++) {
                int numero = h;
                permitidos.add(pool.submit(() -> {
                    largada.await();
                    int pasaron = 0;
                    for (int i = 0; i < pedidosPorHilo; i++) {
                        if (limitador.consumir(IP).permitido()) {
                            pasaron++;
                        }
                        // Mientras, otras IPs entran al mapa y desalojan a las más viejas.
                        limitador.consumir("otra-" + numero + "-" + i);
                    }
                    return pasaron;
                }));
            }
            largada.countDown();
            int total = 0;
            for (Future<Integer> f : permitidos) {
                total += f.get(30, TimeUnit.SECONDS);
            }

            assertThat(total).isEqualTo(1_000);
            assertThat(limitador.baldesEnMemoria()).isEqualTo(64);
        } finally {
            pool.shutdownNow();
        }
    }

    // ---------------------------------------------------------------- configuración

    @Test
    void una_configuracion_sin_sentido_falla_al_armarlo() {
        assertThatThrownBy(() -> limitador(0, 1, Duration.ofMinutes(1))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> limitador(1, 0, Duration.ofMinutes(1))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> limitador(1, 1, Duration.ZERO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> limitador(1, 1, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LimitadorDePedidos(1, 1, Duration.ofMinutes(1), 0, reloj))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------------------------------------------------------------- ayudas

    private LimitadorDePedidos limitador(int rafaga, int recarga, Duration periodo) {
        return new LimitadorDePedidos(rafaga, recarga, periodo, 10_000, reloj);
    }

    private static void gastarTodo(LimitadorDePedidos limitador, String ip, int cuantos) {
        for (int i = 0; i < cuantos; i++) {
            assertThat(limitador.consumir(ip).permitido()).as("pedido %d de %d", i + 1, cuantos).isTrue();
        }
    }

    /** Un reloj que solo avanza cuando el test lo dice. */
    static final class RelojManual extends Clock {

        private volatile Instant ahora = Instant.parse("2026-01-01T00:00:00Z");

        void avanzar(Duration cuanto) {
            ahora = ahora.plus(cuanto);
        }

        @Override
        public Instant instant() {
            return ahora;
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zona) {
            throw new UnsupportedOperationException();
        }
    }
}
