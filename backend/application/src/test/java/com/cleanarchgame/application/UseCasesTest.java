package com.cleanarchgame.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cleanarchgame.application.fakes.FakeCalabozoRepository;
import com.cleanarchgame.application.fakes.FakeCuentaRepository;
import com.cleanarchgame.application.fakes.FakePartidaRepository;
import com.cleanarchgame.application.fakes.FakeRegistroDeRondas;
import com.cleanarchgame.application.fakes.FakeSesionRepository;
import com.cleanarchgame.application.fakes.GeneradorDeTokensFalso;
import com.cleanarchgame.application.fakes.HasheadorFalso;
import com.cleanarchgame.application.vista.VistaCombate;
import com.cleanarchgame.application.vista.VistaEnemigo;
import com.cleanarchgame.application.vista.VistaHechizo;
import com.cleanarchgame.application.vista.VistaPartida;
import com.cleanarchgame.application.vista.VistaPartidaAssembler;
import com.cleanarchgame.application.vista.VistaOpcion;
import com.cleanarchgame.application.vista.VistaRonda;
import com.cleanarchgame.application.vista.VistaSituacion;
import com.cleanarchgame.domain.Apodo;
import com.cleanarchgame.domain.Barajador;
import com.cleanarchgame.domain.Calabozo;
import com.cleanarchgame.domain.Camino;
import com.cleanarchgame.domain.Combate;
import com.cleanarchgame.domain.DatoInvalidoException;
import com.cleanarchgame.domain.Efectividad;
import com.cleanarchgame.domain.EstadoCombate;
import com.cleanarchgame.domain.Fixtures;
import com.cleanarchgame.domain.Partida;
import com.cleanarchgame.domain.ReglaVioladaException;
import com.cleanarchgame.domain.RondaJugada;
import java.lang.reflect.RecordComponent;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class UseCasesTest {

    private static final String REPO_URL = "https://github.com/ejemplo/the-clean-arch-game";
    private static final Barajador IDENTIDAD = ids -> ids;
    /** Rota un lugar la lista que recibe: sobre el orden del contenido devuelve otro, y se nota si se los confunde. */
    private static final Barajador ROTADOR = ids -> {
        List<String> rotada = new ArrayList<>(ids);
        Collections.rotate(rotada, 1);
        return rotada;
    };

    private static final Instant AHORA = Instant.parse("2026-03-04T10:15:30Z");
    private static final String CLAVE = "una-clave-segura";

    /** El jugador de cada test: al registrarse pasa a ser el id que le dio el caso de uso. */
    private UUID jugador = UUID.randomUUID();

    private FakeCuentaRepository cuentas;
    private FakePartidaRepository partidas;
    private FakeCalabozoRepository calabozos;
    private FakeRegistroDeRondas registro;
    private VistaPartidaAssembler assembler;
    private RegistrarJugadorUseCase registrar;
    private VerPartidaUseCase ver;
    private IniciarCombateUseCase iniciar;
    private LanzarHechizoUseCase lanzar;
    private ElegirCaminoUseCase elegirCamino;
    private BajarDeCalabozoUseCase bajar;

    @BeforeEach
    void preparar() {
        armar(IDENTIDAD, Fixtures.calabozo(1), Fixtures.calabozo(2));
    }

    private void armar(Barajador barajador, Calabozo... contenido) {
        cuentas = new FakeCuentaRepository();
        partidas = new FakePartidaRepository();
        registro = new FakeRegistroDeRondas();
        calabozos = new FakeCalabozoRepository(contenido);
        assembler = new VistaPartidaAssembler(calabozos, REPO_URL);
        registrar = new RegistrarJugadorUseCase(cuentas, partidas, new FakeSesionRepository(), new HasheadorFalso(),
                new GeneradorDeTokensFalso(), Optional.empty(), Clock.fixed(AHORA, ZoneOffset.UTC), assembler);
        ver = new VerPartidaUseCase(partidas, assembler);
        iniciar = new IniciarCombateUseCase(partidas, calabozos, barajador, assembler);
        lanzar = new LanzarHechizoUseCase(partidas, calabozos, barajador, assembler, registro,
                Clock.fixed(AHORA, ZoneOffset.UTC));
        elegirCamino = new ElegirCaminoUseCase(partidas, calabozos, barajador, assembler);
        bajar = new BajarDeCalabozoUseCase(partidas, calabozos, assembler);
    }

    /** Registra al jugador y se queda con el id que le dio el caso de uso: con ese id juega el resto del test. */
    private VistaPartida registrarJugador(String apodo) {
        VistaPartida partida = registrar.ejecutar(apodo, CLAVE).partida();
        jugador = cuentas.buscarPorApodo(Apodo.normalizar(apodo)).orElseThrow().jugadorId();
        return partida;
    }

    /** Lanza siempre el hechizo "a" (CRITICO) hasta que el combate deje de estar EN_CURSO. */
    private VistaPartida vencer(String enemigoId) {
        VistaPartida vista = iniciar.ejecutar(jugador, enemigoId);
        while (vista.combate().estado().equals("EN_CURSO")) {
            vista = lanzar.ejecutar(jugador, vista.combate().ronda(), "a").partida();
        }
        return vista;
    }

    /** Lanza como el jugador que tiene la partida a la vista: con la ronda que muestra su combate. */
    private VistaRonda lanzarEnLaRondaVisible(String hechizoId) {
        return lanzar.ejecutar(jugador, ver.ejecutar(jugador).combate().ronda(), hechizoId);
    }

    private VistaEnemigo enemigo(VistaPartida vista, String id) {
        return vista.calabozo().enemigos().stream().filter(e -> e.id().equals(id)).findFirst().orElseThrow();
    }

    // --- Registrar

    @Test
    void registrar_crea_partida_en_calabozo_1() {
        VistaPartida vista = registrarJugador("Ana");

        assertThat(vista.apodo()).isEqualTo("Ana");
        assertThat(vista.calabozo().numero()).isEqualTo(1);
        assertThat(vista.calabozo().total()).isEqualTo(2);
        assertThat(vista.calabozo().nombre()).isEqualTo("Calabozo 1");
        assertThat(vista.calabozo().introduccion()).isEqualTo("introduccion 1");
        assertThat(vista.calabozo().enemigos()).extracting(VistaEnemigo::id).containsExactly("m1", "m2", "boss");
        assertThat(vista.combate()).isNull();
        assertThat(vista.puedeBajar()).isFalse();
        assertThat(vista.terminada()).isFalse();
        assertThat(vista.caminoElegido()).isNull();
        assertThat(partidas.guardados()).isEqualTo(1);
        assertThat(partidas.buscar(jugador)).isPresent();
    }

    @Test
    void registrar_el_mismo_apodo_otra_vez_falla_y_no_pisa_el_progreso() {
        registrarJugador("Ana");
        iniciar.ejecutar(jugador, "m1");
        int guardadosAntes = partidas.guardados();

        assertThatThrownBy(() -> registrar.ejecutar("ana", "otra-clave-larga"))
                .isInstanceOf(DatoInvalidoException.class);

        VistaPartida vista = ver.ejecutar(jugador);
        assertThat(vista.apodo()).isEqualTo("Ana");
        assertThat(vista.combate()).isNotNull();
        assertThat(vista.combate().enemigoId()).isEqualTo("m1");
        assertThat(partidas.guardados()).isEqualTo(guardadosAntes);
    }

    @Test
    void registrar_con_apodo_invalido_no_guarda() {
        assertThatThrownBy(() -> registrar.ejecutar("  ", CLAVE))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(partidas.guardados()).isZero();
    }

    // --- Ver

    @Test
    void ver_partida_de_jugador_desconocido() {
        assertThatThrownBy(() -> ver.ejecutar(UUID.randomUUID())).isInstanceOf(NoEncontradoException.class);
    }

    @Test
    void los_demas_casos_de_uso_tambien_fallan_con_jugador_desconocido() {
        UUID desconocido = UUID.randomUUID();

        assertThatThrownBy(() -> iniciar.ejecutar(desconocido, "m1")).isInstanceOf(NoEncontradoException.class);
        assertThatThrownBy(() -> lanzar.ejecutar(desconocido, 0, "a")).isInstanceOf(NoEncontradoException.class);
        assertThatThrownBy(() -> elegirCamino.ejecutar(desconocido, Camino.ESTRANGULAR))
                .isInstanceOf(NoEncontradoException.class);
        assertThatThrownBy(() -> bajar.ejecutar(desconocido)).isInstanceOf(NoEncontradoException.class);
        assertThat(partidas.guardados()).isZero();
    }

    @Test
    void ver_partida_no_guarda() {
        registrarJugador("Ana");
        int guardadosAntes = partidas.guardados();

        ver.ejecutar(jugador);

        assertThat(partidas.guardados()).isEqualTo(guardadosAntes);
    }

    @Test
    void calabozo_inexistente_lanza_no_encontrado() {
        assertThatThrownBy(() -> calabozos.buscar(99)).isInstanceOf(NoEncontradoException.class);
    }

    // --- Lo que la vista expone

    @Test
    void la_vista_nunca_expone_efectividad() {
        assertThat(nombresDeComponentes(VistaHechizo.class)).containsExactly("id", "nombre");
        assertThat(nombresDeComponentes(VistaSituacion.class)).containsExactly("contexto", "codigo", "hechizos");
        assertThat(nombresDeComponentes(VistaCombate.class)).containsExactly("enemigoId", "vidaEnemigo",
                "vidaMaxima", "corazones", "corazonesMaximos", "estado", "ronda", "situacion");

        registrarJugador("Ana");
        String vista = iniciar.ejecutar(jugador, "m1").toString();

        assertThat(vista).doesNotContain("CRITICO", "PARCIAL", "ERROR", "Explicacion", "codigo arreglado");
    }

    private static List<String> nombresDeComponentes(Class<? extends Record> tipo) {
        return Arrays.stream(tipo.getRecordComponents()).map(RecordComponent::getName).toList();
    }

    @Test
    void iniciar_combate_muestra_combate_con_valores_iniciales() {
        registrarJugador("Ana");

        VistaCombate combate = iniciar.ejecutar(jugador, "m1").combate();

        assertThat(combate.enemigoId()).isEqualTo("m1");
        assertThat(combate.vidaEnemigo()).isEqualTo(4);
        assertThat(combate.vidaMaxima()).isEqualTo(4);
        assertThat(combate.corazones()).isEqualTo(5);
        assertThat(combate.corazonesMaximos()).isEqualTo(5);
        assertThat(combate.estado()).isEqualTo("EN_CURSO");
        assertThat(combate.ronda()).isZero();
        assertThat(combate.situacion().contexto()).isEqualTo("contexto m1-s1");
        assertThat(combate.situacion().codigo()).isEqualTo("codigo m1-s1");
        assertThat(combate.situacion().hechizos()).extracting(VistaHechizo::id).containsExactlyInAnyOrder("a", "b", "c");
        assertThat(combate.situacion().hechizos()).extracting(VistaHechizo::nombre)
                .containsExactlyInAnyOrder("Hechizo critico", "Hechizo parcial", "Hechizo erroneo");
        assertThat(partidas.guardados()).isEqualTo(2);
    }

    @Test
    void vida_maxima_depende_del_tipo_de_enemigo() {
        registrarJugador("Ana");
        vencer("m1");
        vencer("m2");

        VistaPartida vista = iniciar.ejecutar(jugador, "boss");

        assertThat(enemigo(vista, "m1").tipo()).isEqualTo("MENOR");
        assertThat(enemigo(vista, "boss").tipo()).isEqualTo("BOSS");
        assertThat(vista.combate().vidaMaxima()).isEqualTo(10);
        assertThat(vista.combate().vidaEnemigo()).isEqualTo(10);
    }

    @Test
    void ver_partida_dos_veces_devuelve_misma_situacion_y_mismo_orden() {
        armar(ROTADOR, Fixtures.calabozo(1), Fixtures.calabozo(2));
        registrarJugador("Ana");
        iniciar.ejecutar(jugador, "m1");
        List<String> ordenDelCombate = partidas.buscar(jugador).orElseThrow().combate().orElseThrow().ordenHechizos();

        VistaPartida primera = ver.ejecutar(jugador);
        VistaPartida segunda = ver.ejecutar(jugador);

        assertThat(segunda).isEqualTo(primera);
        assertThat(primera.combate().situacion().hechizos()).extracting(VistaHechizo::id)
                .containsExactlyElementsOf(ordenDelCombate);
        assertThat(ordenDelCombate).isNotEqualTo(List.of("a", "b", "c"));
    }

    // --- Lanzar hechizo

    @Test
    void lanzar_hechizo_guarda_y_devuelve_resultado_con_partida_actualizada() {
        registrarJugador("Ana");
        iniciar.ejecutar(jugador, "m1");
        int guardadosAntes = partidas.guardados();

        VistaRonda ronda = lanzar.ejecutar(jugador, 0, "a");

        assertThat(ronda.efectividad()).isEqualTo("CRITICO");
        assertThat(ronda.explicacion()).isEqualTo("Explicacion critica");
        assertThat(ronda.codigoArreglado()).isEqualTo("codigo arreglado m1-s1");
        assertThat(ronda.danio()).isEqualTo(2);
        assertThat(ronda.partida().combate().vidaEnemigo()).isEqualTo(2);
        assertThat(ronda.partida().combate().ronda()).isEqualTo(1);
        assertThat(ronda.partida().combate().situacion().contexto()).isEqualTo("contexto m1-s2");
        assertThat(partidas.guardados()).isEqualTo(guardadosAntes + 1);
        assertThat(ver.ejecutar(jugador)).isEqualTo(ronda.partida());
    }

    @Test
    void lanzar_un_critico_devuelve_las_otras_opciones_en_la_vista() {
        registrarJugador("Ana");
        iniciar.ejecutar(jugador, "m1");

        VistaRonda ronda = lanzar.ejecutar(jugador, 0, "a");

        assertThat(ronda.otrasOpciones()).containsExactly(
                new VistaOpcion("Hechizo parcial", "PARCIAL", "Explicacion parcial"),
                new VistaOpcion("Hechizo erroneo", "ERROR", "Explicacion erronea"));
    }

    @Test
    void lanzar_hechizo_erroneo_resta_un_corazon_y_no_da_codigo_arreglado() {
        registrarJugador("Ana");
        iniciar.ejecutar(jugador, "m1");

        VistaRonda ronda = lanzar.ejecutar(jugador, 0, "c");

        assertThat(ronda.efectividad()).isEqualTo("ERROR");
        assertThat(ronda.explicacion()).isEqualTo("Explicacion erronea");
        assertThat(ronda.codigoArreglado()).isNull();
        assertThat(ronda.danio()).isZero();
        assertThat(ronda.otrasOpciones()).isEmpty();
        assertThat(ronda.partida().combate().corazones()).isEqualTo(4);
        assertThat(ronda.partida().combate().vidaEnemigo()).isEqualTo(4);
    }

    @Test
    void combate_perdido_o_ganado_no_expone_situacion() {
        registrarJugador("Ana");
        iniciar.ejecutar(jugador, "m1");
        VistaPartida perdido = null;
        for (int i = 0; i < 5; i++) {
            perdido = lanzarEnLaRondaVisible("c").partida();
        }
        assertThat(perdido.combate().estado()).isEqualTo("PERDIDO");
        assertThat(perdido.combate().situacion()).isNull();

        VistaPartida ganado = vencer("m1");

        assertThat(ganado.combate().estado()).isEqualTo("GANADO");
        assertThat(ganado.combate().situacion()).isNull();
    }

    @Test
    void lanzar_con_una_ronda_ya_jugada_no_guarda_ni_cambia_la_partida() {
        registrarJugador("Ana");
        int ronda = iniciar.ejecutar(jugador, "m1").combate().ronda();
        VistaPartida trasElPrimero = lanzar.ejecutar(jugador, ronda, "a").partida();
        int guardadosAntes = partidas.guardados();

        // El mismo pedido otra vez (un reintento, otra pestaña): la situación nueva también tiene un "a".
        assertThatThrownBy(() -> lanzar.ejecutar(jugador, ronda, "a")).isInstanceOf(ReglaVioladaException.class);

        assertThat(partidas.guardados()).isEqualTo(guardadosAntes);
        assertThat(ver.ejecutar(jugador)).isEqualTo(trasElPrimero);
    }

    @Test
    void un_lanzamiento_con_una_ronda_del_combate_anterior_no_se_juega_contra_el_siguiente() {
        registrarJugador("Ana");
        // Una pestaña se queda con esta pantalla: la primera ronda contra m1.
        int rondaVieja = iniciar.ejecutar(jugador, "m1").combate().ronda();
        lanzar.ejecutar(jugador, rondaVieja, "a");
        assertThat(lanzar.ejecutar(jugador, rondaVieja + 1, "a").partida().combate().estado()).isEqualTo("GANADO");
        VistaPartida contraM2 = iniciar.ejecutar(jugador, "m2");
        assertThat(contraM2.combate().ronda()).isEqualTo(2);
        int guardadosAntes = partidas.guardados();

        // m2 también tiene un "c": si la ronda vieja valiera, el jugador perdería un corazón por algo que no vio.
        assertThatThrownBy(() -> lanzar.ejecutar(jugador, rondaVieja, "c")).isInstanceOf(ReglaVioladaException.class);

        assertThat(partidas.guardados()).isEqualTo(guardadosAntes);
        assertThat(ver.ejecutar(jugador)).isEqualTo(contraM2);
    }

    @Test
    void la_vista_muestra_la_ronda_que_sigue_en_la_partida_tambien_despues_de_bajar() {
        registrarJugador("Ana");
        assertThat(iniciar.ejecutar(jugador, "m1").combate().ronda()).isZero();
        lanzar.ejecutar(jugador, 0, "c");
        lanzar.ejecutar(jugador, 1, "a");
        lanzar.ejecutar(jugador, 2, "a");

        assertThat(iniciar.ejecutar(jugador, "m2").combate().ronda()).isEqualTo(3);
        lanzar.ejecutar(jugador, 3, "a");
        lanzar.ejecutar(jugador, 4, "a");
        assertThat(vencer("boss").combate().ronda()).isEqualTo(10);
        bajar.ejecutar(jugador);

        VistaPartida enElCalabozo2 = iniciar.ejecutar(jugador, "m1");

        assertThat(enElCalabozo2.calabozo().numero()).isEqualTo(2);
        assertThat(enElCalabozo2.combate().ronda()).isEqualTo(10);
        assertThat(lanzar.ejecutar(jugador, 10, "a").partida().combate().ronda()).isEqualTo(11);
    }

    // --- Reglas violadas

    @Test
    void regla_violada_no_guarda() {
        partidas.precargar(Partida.nueva(jugador, "Ana"));

        assertThatThrownBy(() -> bajar.ejecutar(jugador)).isInstanceOf(ReglaVioladaException.class);
        assertThatThrownBy(() -> iniciar.ejecutar(jugador, "m2")).isInstanceOf(ReglaVioladaException.class);
        assertThatThrownBy(() -> lanzar.ejecutar(jugador, 0, "a")).isInstanceOf(ReglaVioladaException.class);
        assertThatThrownBy(() -> elegirCamino.ejecutar(jugador, Camino.ESTRANGULAR))
                .isInstanceOf(ReglaVioladaException.class);

        assertThat(partidas.guardados()).isZero();
        assertThat(ver.ejecutar(jugador).combate()).isNull();
    }

    @Test
    void lanzar_anota_la_ronda_con_lo_que_se_jugo() {
        registrarJugador("Ana");
        iniciar.ejecutar(jugador, "m1");

        lanzar.ejecutar(jugador, 0, "b");

        assertThat(registro.todas()).containsExactly(new RondaJugada(jugador, 0, 1, "m1", "m1-s1", "b",
                Efectividad.PARCIAL, EstadoCombate.EN_CURSO, AHORA));
    }

    @Test
    void la_ronda_que_gana_el_combate_se_anota_como_ganado() {
        registrarJugador("Ana");
        vencer("m1");

        assertThat(registro.todas()).hasSize(2);
        assertThat(registro.todas().get(0).estadoCombate()).isEqualTo(EstadoCombate.EN_CURSO);
        assertThat(registro.todas().get(1).estadoCombate()).isEqualTo(EstadoCombate.GANADO);
    }

    @Test
    void la_que_deja_sin_corazones_se_anota_como_perdido() {
        registrarJugador("Ana");
        VistaPartida vista = iniciar.ejecutar(jugador, "m1");
        while (vista.combate().estado().equals("EN_CURSO")) {
            vista = lanzar.ejecutar(jugador, vista.combate().ronda(), "c").partida();
        }

        assertThat(registro.todas()).hasSize(Combate.CORAZONES_INICIALES);
        assertThat(registro.todas()).allMatch(r -> r.efectividad() == Efectividad.ERROR);
        assertThat(registro.todas().get(Combate.CORAZONES_INICIALES - 1).estadoCombate())
                .isEqualTo(EstadoCombate.PERDIDO);
    }

    @Test
    void un_lanzamiento_rechazado_no_anota_nada() {
        registrarJugador("Ana");
        int ronda = iniciar.ejecutar(jugador, "m1").combate().ronda();
        lanzar.ejecutar(jugador, ronda, "a");
        assertThat(registro.todas()).hasSize(1);

        assertThatThrownBy(() -> lanzar.ejecutar(jugador, ronda, "a")).isInstanceOf(ReglaVioladaException.class);
        assertThatThrownBy(() -> lanzar.ejecutar(jugador, ronda + 1, "no-existe"))
                .isInstanceOf(ReglaVioladaException.class);

        assertThat(registro.todas()).hasSize(1);
    }

    @Test
    void la_ronda_que_vence_al_boss_se_anota_en_su_calabozo_aunque_despues_se_baje() {
        registrarJugador("Ana");
        vencer("m1");
        vencer("m2");
        vencer("boss");
        int anotadas = registro.todas().size();
        bajar.ejecutar(jugador);

        RondaJugada ultima = registro.todas().get(anotadas - 1);

        assertThat(ver.ejecutar(jugador).calabozo().numero()).isEqualTo(2);
        assertThat(ultima.calabozo()).isEqualTo(1);
        assertThat(ultima.enemigoId()).isEqualTo("boss");
        assertThat(ultima.estadoCombate()).isEqualTo(EstadoCombate.GANADO);
    }

    @Test
    void hechizo_inexistente_no_guarda() {
        registrarJugador("Ana");
        iniciar.ejecutar(jugador, "m1");
        int guardadosAntes = partidas.guardados();

        assertThatThrownBy(() -> lanzar.ejecutar(jugador, 0, "no-existe")).isInstanceOf(ReglaVioladaException.class);

        assertThat(partidas.guardados()).isEqualTo(guardadosAntes);
    }

    // --- Contenido que cambió con un combate guardado

    @Test
    void un_orden_de_hechizos_que_el_contenido_ya_no_reconoce_no_traba_la_partida() {
        // Se guardó con una letra que una edición del contenido renombró ("x" pasó a ser "c").
        Combate guardado = Combate.rehidratar("m1", 4, 5, 0, 0, List.of("b", "x", "a"), null, EstadoCombate.EN_CURSO);
        partidas.precargar(Partida.rehidratar(jugador, "Ana", 1, Set.of(), 0, guardado, null, false));

        VistaPartida vista = ver.ejecutar(jugador);

        assertThat(vista.combate().situacion().hechizos()).extracting(VistaHechizo::id).containsExactly("a", "b", "c");
        assertThat(lanzar.ejecutar(jugador, 0, "c").efectividad()).isEqualTo("ERROR");
    }

    @Test
    void un_combate_contra_un_enemigo_que_ya_no_existe_se_ve_como_sin_combate_y_se_reemplaza() {
        Combate huerfano = Combate.rehidratar("c1-renombrado", 3, 4, 1, 2, List.of("a", "b", "c"), null,
                EstadoCombate.EN_CURSO);
        partidas.precargar(Partida.rehidratar(jugador, "Ana", 1, Set.of(), 2, huerfano, null, false));

        VistaPartida vista = ver.ejecutar(jugador);

        assertThat(vista.combate()).isNull();
        assertThat(enemigo(vista, "m1").disponible()).isTrue();
        VistaPartida nuevo = iniciar.ejecutar(jugador, "m1");
        assertThat(nuevo.combate().enemigoId()).isEqualTo("m1");
        assertThat(nuevo.combate().vidaEnemigo()).isEqualTo(4);
        // El combate descartado ya había mostrado las rondas 0 y 1: el nuevo sigue la cuenta.
        assertThat(nuevo.combate().ronda()).isEqualTo(2);
    }

    // --- Disponible

    @Test
    void disponible_es_solo_el_siguiente_en_orden() {
        VistaPartida inicio = registrarJugador("Ana");

        assertThat(enemigo(inicio, "m1").disponible()).isTrue();
        assertThat(enemigo(inicio, "m2").disponible()).isFalse();
        assertThat(enemigo(inicio, "boss").disponible()).isFalse();

        vencer("m1");
        VistaPartida despues = ver.ejecutar(jugador);

        assertThat(enemigo(despues, "m1").vencido()).isTrue();
        assertThat(enemigo(despues, "m1").disponible()).isFalse();
        assertThat(enemigo(despues, "m2").vencido()).isFalse();
        assertThat(enemigo(despues, "m2").disponible()).isTrue();
        assertThat(enemigo(despues, "boss").disponible()).isFalse();
    }

    @Test
    void disponible_se_bloquea_con_un_combate_abierto() {
        registrarJugador("Ana");

        VistaPartida vista = iniciar.ejecutar(jugador, "m1");

        assertThat(vista.calabozo().enemigos()).noneMatch(VistaEnemigo::disponible);
    }

    @Test
    void disponible_es_el_boss_final_de_una_partida_terminada() {
        armar(IDENTIDAD, Fixtures.calabozoFinal(1));
        registrarJugador("Ana");
        vencer("m1");
        vencer("m2");
        VistaPartida terminada = terminarBossFinal(Camino.ESTRANGULAR);

        assertThat(terminada.terminada()).isTrue();
        assertThat(enemigo(terminada, "m1").disponible()).isFalse();
        assertThat(enemigo(terminada, "m2").disponible()).isFalse();
        assertThat(enemigo(terminada, "boss-final").vencido()).isTrue();
        assertThat(enemigo(terminada, "boss-final").disponible()).isTrue();
    }

    @Test
    void boss_final_no_esta_disponible_al_empezar_el_calabozo_final() {
        armar(IDENTIDAD, Fixtures.calabozoFinal(1));

        VistaPartida inicio = registrarJugador("Ana");

        assertThat(enemigo(inicio, "m1").disponible()).isTrue();
        assertThat(enemigo(inicio, "m2").disponible()).isFalse();
        assertThat(enemigo(inicio, "boss-final").disponible()).isFalse();
    }

    @Test
    void partida_terminada_puede_volver_a_pelear_al_boss_final_y_el_combate_se_bloquea() {
        armar(IDENTIDAD, Fixtures.calabozoFinal(1));
        registrarJugador("Ana");
        vencer("m1");
        vencer("m2");
        terminarBossFinal(Camino.ESTRANGULAR);

        VistaPartida otraVez = iniciar.ejecutar(jugador, "boss-final");

        assertThat(otraVez.terminada()).isTrue();
        assertThat(otraVez.combate().estado()).isEqualTo("EN_CURSO");
        assertThat(otraVez.combate().vidaEnemigo()).isEqualTo(14);
        assertThat(otraVez.calabozo().enemigos()).noneMatch(VistaEnemigo::disponible);
    }

    @Test
    void boss_final_esperando_camino_no_termina_la_partida_ni_esta_disponible() {
        armar(IDENTIDAD, Fixtures.calabozoFinal(1));
        registrarJugador("Ana");
        vencer("m1");
        vencer("m2");

        VistaPartida vista = ver.ejecutar(jugador);

        assertThat(enemigo(vista, "boss-final").disponible()).isTrue(); // es el siguiente en orden
        vencer("boss-final"); // llega hasta ESPERANDO_CAMINO
        assertThat(ver.ejecutar(jugador).terminada()).isFalse();
        assertThat(ver.ejecutar(jugador).calabozo().enemigos()).noneMatch(VistaEnemigo::disponible);
    }

    // --- Camino y boss final

    private VistaPartida terminarBossFinal(Camino camino) {
        VistaPartida vista = vencer("boss-final");
        assertThat(vista.combate().estado()).isEqualTo("ESPERANDO_CAMINO");
        return terminarDesdeEsperandoCamino(camino);
    }

    private VistaPartida terminarDesdeEsperandoCamino(Camino camino) {
        VistaPartida vista = elegirCamino.ejecutar(jugador, camino);
        while (vista.combate().estado().equals("EN_CURSO")) {
            vista = lanzar.ejecutar(jugador, vista.combate().ronda(), "a").partida();
        }
        return vista;
    }

    @Test
    void elegir_camino_reanuda_el_combate_y_guarda() {
        armar(IDENTIDAD, Fixtures.calabozoFinal(1));
        registrarJugador("Ana");
        vencer("m1");
        vencer("m2");

        VistaPartida esperando = vencer("boss-final");

        assertThat(esperando.combate().estado()).isEqualTo("ESPERANDO_CAMINO");
        assertThat(esperando.combate().situacion()).isNull();
        assertThat(esperando.combate().vidaMaxima()).isEqualTo(14);
        assertThat(esperando.combate().vidaEnemigo()).isEqualTo(6);
        int guardadosAntes = partidas.guardados();

        VistaPartida vista = elegirCamino.ejecutar(jugador, Camino.REFACTOR_INTERNO);

        assertThat(vista.combate().estado()).isEqualTo("EN_CURSO");
        assertThat(vista.combate().situacion().contexto()).isEqualTo("contexto boss-final-REFACTOR_INTERNO-1");
        assertThat(partidas.guardados()).isEqualTo(guardadosAntes + 1);
    }

    @Test
    void reenviar_la_eleccion_de_camino_se_rechaza_y_no_guarda() {
        armar(IDENTIDAD, Fixtures.calabozoFinal(1));
        registrarJugador("Ana");
        vencer("m1");
        vencer("m2");
        vencer("boss-final");
        VistaPartida elegido = elegirCamino.ejecutar(jugador, Camino.ESTRANGULAR);
        int guardadosAntes = partidas.guardados();

        // Elegir solo vale mientras el combate espera el camino: el reenvío no necesita contador de rondas.
        assertThatThrownBy(() -> elegirCamino.ejecutar(jugador, Camino.ESTRANGULAR))
                .isInstanceOf(ReglaVioladaException.class);

        assertThat(partidas.guardados()).isEqualTo(guardadosAntes);
        assertThat(ver.ejecutar(jugador)).isEqualTo(elegido);
    }

    @Test
    void camino_elegido_aparece_al_terminar() {
        armar(IDENTIDAD, Fixtures.calabozoFinal(1));
        registrarJugador("Ana");
        vencer("m1");
        vencer("m2");

        VistaPartida terminada = terminarBossFinal(Camino.REFACTOR_INTERNO);

        assertThat(terminada.caminoElegido()).isEqualTo("REFACTOR_INTERNO");
        assertThat(terminada.combate().estado()).isEqualTo("GANADO");
    }

    // --- Flujo y repo

    @Test
    void flujo_completo() {
        registrarJugador("Ana");
        assertThat(ver.ejecutar(jugador).puedeBajar()).isFalse();

        vencer("m1");
        vencer("m2");
        VistaPartida conBossVencido = vencer("boss");

        assertThat(conBossVencido.calabozo().enemigos()).allMatch(VistaEnemigo::vencido);
        assertThat(conBossVencido.puedeBajar()).isTrue();

        int guardadosAntes = partidas.guardados();
        VistaPartida abajo = bajar.ejecutar(jugador);

        assertThat(partidas.guardados()).isEqualTo(guardadosAntes + 1);
        assertThat(abajo.calabozo().numero()).isEqualTo(2);
        assertThat(abajo.calabozo().nombre()).isEqualTo("Calabozo 2");
        assertThat(abajo.combate()).isNull();
        assertThat(abajo.puedeBajar()).isFalse();
        assertThat(abajo.calabozo().enemigos()).noneMatch(VistaEnemigo::vencido);
        assertThat(enemigo(abajo, "m1").disponible()).isTrue();
    }

    @Test
    void repo_url_solo_al_terminar() {
        armar(IDENTIDAD, Fixtures.calabozoFinal(1));
        VistaPartida inicio = registrarJugador("Ana");
        assertThat(inicio.repoUrl()).isNull();

        vencer("m1");
        vencer("m2");
        VistaPartida esperandoCamino = vencer("boss-final");
        assertThat(esperandoCamino.terminada()).isFalse();
        assertThat(esperandoCamino.repoUrl()).isNull();

        VistaPartida terminada = terminarDesdeEsperandoCamino(Camino.ESTRANGULAR);

        assertThat(terminada.terminada()).isTrue();
        assertThat(terminada.repoUrl()).isEqualTo(REPO_URL);
        assertThat(ver.ejecutar(jugador).repoUrl()).isEqualTo(REPO_URL);
    }
}
