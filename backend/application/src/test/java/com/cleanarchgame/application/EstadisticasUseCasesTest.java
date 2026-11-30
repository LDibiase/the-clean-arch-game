package com.cleanarchgame.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cleanarchgame.application.fakes.FakeCalabozoRepository;
import com.cleanarchgame.application.fakes.FakeCuentaRepository;
import com.cleanarchgame.application.fakes.FakePartidaRepository;
import com.cleanarchgame.application.fakes.FakeRegistroDeRondas;
import com.cleanarchgame.application.fakes.FakeSesionRepository;
import com.cleanarchgame.application.fakes.HasheadorFalso;
import com.cleanarchgame.application.vista.VistaConteo;
import com.cleanarchgame.application.vista.VistaEstadisticas;
import com.cleanarchgame.application.vista.VistaJugador;
import com.cleanarchgame.application.vista.VistaPaginaDeJugadores;
import com.cleanarchgame.domain.Cuenta;
import com.cleanarchgame.domain.DatoInvalidoException;
import com.cleanarchgame.domain.Efectividad;
import com.cleanarchgame.domain.EstadoCombate;
import com.cleanarchgame.domain.Fixtures;
import com.cleanarchgame.domain.Partida;
import com.cleanarchgame.domain.RondaJugada;
import com.cleanarchgame.domain.Sesion;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EstadisticasUseCasesTest {

    private static final Instant AHORA = Instant.parse("2026-03-04T10:15:30Z");

    private FakeCuentaRepository cuentas;
    private FakePartidaRepository partidas;
    private FakeSesionRepository sesiones;
    private FakeRegistroDeRondas registro;
    private HasheadorFalso hasheador;
    private VerEstadisticasUseCase ver;
    private BuscarJugadoresUseCase buscar;
    private ReiniciarContrasenaUseCase reiniciar;

    @BeforeEach
    void preparar() {
        cuentas = new FakeCuentaRepository();
        partidas = new FakePartidaRepository();
        sesiones = new FakeSesionRepository();
        registro = new FakeRegistroDeRondas();
        hasheador = new HasheadorFalso();
        FakeCalabozoRepository calabozos = new FakeCalabozoRepository(Fixtures.calabozo(1), Fixtures.calabozo(2),
                Fixtures.calabozo(3), Fixtures.calabozo(4), Fixtures.calabozo(5), Fixtures.calabozo(6));
        ver = new VerEstadisticasUseCase(cuentas, partidas, registro, calabozos);
        buscar = new BuscarJugadoresUseCase(cuentas, partidas, registro, calabozos);
        reiniciar = new ReiniciarContrasenaUseCase(cuentas, sesiones, hasheador);
    }

    private UUID jugador(String apodo) {
        UUID id = UUID.randomUUID();
        cuentas.guardar(Cuenta.nueva(id, apodo, "hash:viejaclave", AHORA));
        partidas.guardar(Partida.nueva(id, apodo));
        return id;
    }

    private void anotar(UUID id, int calabozo, Efectividad efectividad, EstadoCombate estado, Instant cuando) {
        registro.anotar(new RondaJugada(id, 0, calabozo, "m1", "m1-s1", "a", efectividad, estado, cuando));
    }

    // --- Ver estadísticas

    @Test
    void ver_estadisticas_resume_lo_jugado() {
        UUID ana = jugador("Ana");
        Instant primera = Instant.parse("2026-03-01T09:00:00Z");
        Instant ultima = Instant.parse("2026-03-02T18:30:00Z");
        anotar(ana, 1, Efectividad.CRITICO, EstadoCombate.EN_CURSO, primera);
        anotar(ana, 1, Efectividad.PARCIAL, EstadoCombate.EN_CURSO, Instant.parse("2026-03-01T09:05:00Z"));
        anotar(ana, 2, Efectividad.ERROR, EstadoCombate.PERDIDO, ultima);
        anotar(UUID.randomUUID(), 1, Efectividad.CRITICO, EstadoCombate.EN_CURSO, ultima);

        VistaEstadisticas vista = ver.ejecutar(ana);

        assertThat(vista.apodo()).isEqualTo("Ana");
        assertThat(vista.calabozoActual()).isEqualTo(1);
        assertThat(vista.terminada()).isFalse();
        assertThat(vista.caminoElegido()).isNull();
        assertThat(vista.total()).isEqualTo(new VistaConteo(3, 1, 1, 1, 33));
        assertThat(vista.porCalabozo()).hasSize(6);
        assertThat(vista.porCalabozo().get(0)).isEqualTo(new VistaConteo(2, 1, 1, 0, 50));
        assertThat(vista.porCalabozo().get(1)).isEqualTo(new VistaConteo(1, 0, 0, 1, 0));
        assertThat(vista.porCalabozo().subList(2, 6)).containsOnly(new VistaConteo(0, 0, 0, 0, 0));
        assertThat(vista.combatesPerdidos()).isEqualTo(1);
        assertThat(vista.primeraJugada()).isEqualTo("2026-03-01T09:00:00Z");
        assertThat(vista.ultimaJugada()).isEqualTo("2026-03-02T18:30:00Z");
    }

    @Test
    void ver_estadisticas_sin_rondas_devuelve_ceros_y_fechas_null() {
        UUID ana = jugador("Ana");

        VistaEstadisticas vista = ver.ejecutar(ana);

        assertThat(vista.total()).isEqualTo(new VistaConteo(0, 0, 0, 0, 0));
        assertThat(vista.porCalabozo()).hasSize(6).containsOnly(new VistaConteo(0, 0, 0, 0, 0));
        assertThat(vista.combatesPerdidos()).isZero();
        assertThat(vista.primeraJugada()).isNull();
        assertThat(vista.ultimaJugada()).isNull();
    }

    @Test
    void ver_estadisticas_de_jugador_sin_cuenta_o_sin_partida_lanza_no_encontrado() {
        UUID sinCuenta = UUID.randomUUID();
        partidas.guardar(Partida.nueva(sinCuenta, "Fantasma"));
        UUID sinPartida = UUID.randomUUID();
        cuentas.guardar(Cuenta.nueva(sinPartida, "Vacio", "hash:x", AHORA));

        assertThatThrownBy(() -> ver.ejecutar(sinCuenta)).isInstanceOf(NoEncontradoException.class);
        assertThatThrownBy(() -> ver.ejecutar(sinPartida)).isInstanceOf(NoEncontradoException.class);
    }

    // --- Buscar jugadores

    @Test
    void buscar_filtra_por_fragmento_sin_distinguir_mayusculas_y_ordena_por_apodo() {
        jugador("Zoe");
        jugador("Bruno");
        UUID ana = jugador("Ana");
        UUID mariana = jugador("MARIANA");
        anotar(ana, 1, Efectividad.CRITICO, EstadoCombate.EN_CURSO, Instant.parse("2026-03-01T09:00:00Z"));
        anotar(ana, 1, Efectividad.ERROR, EstadoCombate.EN_CURSO, Instant.parse("2026-03-02T09:00:00Z"));

        VistaPaginaDeJugadores pagina = buscar.ejecutar("  AnA ", 0);

        assertThat(pagina.jugadores()).containsExactly(
                new VistaJugador(ana.toString(), "Ana", 1, false, 50, "2026-03-02T09:00:00Z"),
                new VistaJugador(mariana.toString(), "MARIANA", 1, false, 0, null));
        assertThat(pagina.pagina()).isZero();
        assertThat(pagina.haySiguiente()).isFalse();
        assertThat(buscar.ejecutar(null, 0).jugadores()).extracting(VistaJugador::apodo)
                .containsExactly("Ana", "Bruno", "MARIANA", "Zoe");
        assertThat(buscar.ejecutar("", 0).jugadores()).hasSize(4);
    }

    @Test
    void buscar_pagina_de_a_20_y_avisa_si_hay_siguiente() {
        for (int i = 1; i <= 21; i++) {
            jugador(String.format("Jugador%02d", i));
        }

        VistaPaginaDeJugadores primera = buscar.ejecutar("", 0);
        VistaPaginaDeJugadores segunda = buscar.ejecutar("", 1);

        assertThat(primera.jugadores()).hasSize(20);
        assertThat(primera.jugadores().get(0).apodo()).isEqualTo("Jugador01");
        assertThat(primera.haySiguiente()).isTrue();
        assertThat(segunda.jugadores()).extracting(VistaJugador::apodo).containsExactly("Jugador21");
        assertThat(segunda.pagina()).isEqualTo(1);
        assertThat(segunda.haySiguiente()).isFalse();
        VistaPaginaDeJugadores lejana = buscar.ejecutar("", 5);
        assertThat(lejana.jugadores()).isEmpty();
        assertThat(lejana.pagina()).isEqualTo(5);
        assertThat(lejana.haySiguiente()).isFalse();
        assertThat(buscar.ejecutar("", -3).pagina()).isZero();
    }

    @Test
    void buscar_omite_la_cuenta_sin_partida_y_corta_el_fragmento_a_20_caracteres() {
        jugador("Ana");
        cuentas.guardar(Cuenta.nueva(UUID.randomUUID(), "Anabela", "hash:x", AHORA));

        assertThat(buscar.ejecutar("ana", 0).jugadores()).extracting(VistaJugador::apodo).containsExactly("Ana");
        // Con el fragmento recortado a 20 caracteres, lo que sobra no cuenta.
        assertThat(buscar.ejecutar("ana" + "z".repeat(40), 0).jugadores()).isEmpty();
        assertThat(buscar.ejecutar("ana".repeat(10), 0).jugadores()).isEmpty();
    }

    // --- Reiniciar contraseña

    @Test
    void reiniciar_contrasena_cambia_el_hash_y_cierra_todas_las_sesiones() {
        UUID ana = jugador("Ana");
        UUID otro = jugador("Otro");
        sesiones.guardar(Sesion.deJugador("h1", ana, AHORA));
        sesiones.guardar(Sesion.deJugador("h2", ana, AHORA));
        sesiones.guardar(Sesion.deJugador("h3", otro, AHORA));

        reiniciar.ejecutar(ana, "nuevaclave1");

        assertThat(cuentas.buscar(ana).orElseThrow().hashDeContrasena()).isEqualTo("hash:nuevaclave1");
        assertThat(cuentas.buscar(ana).orElseThrow().apodo()).isEqualTo("Ana");
        assertThat(sesiones.todas()).extracting(Sesion::jugadorId).containsExactly(otro);
    }

    @Test
    void reiniciar_contrasena_con_contrasena_corta_no_cambia_nada() {
        UUID ana = jugador("Ana");
        sesiones.guardar(Sesion.deJugador("h1", ana, AHORA));

        assertThatThrownBy(() -> reiniciar.ejecutar(ana, "corta")).isInstanceOf(DatoInvalidoException.class);

        assertThat(cuentas.buscar(ana).orElseThrow().hashDeContrasena()).isEqualTo("hash:viejaclave");
        assertThat(sesiones.todas()).hasSize(1);
    }

    @Test
    void reiniciar_contrasena_de_jugador_inexistente_lanza_no_encontrado() {
        UUID fantasma = UUID.randomUUID();
        sesiones.guardar(Sesion.deJugador("h1", fantasma, AHORA));

        assertThatThrownBy(() -> reiniciar.ejecutar(fantasma, "nuevaclave1"))
                .isInstanceOf(NoEncontradoException.class);

        assertThat(sesiones.todas()).hasSize(1);
    }
}
