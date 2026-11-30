package com.cleanarchgame.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.cleanarchgame.application.fakes.FakeCalabozoRepository;
import com.cleanarchgame.application.fakes.FakeCuentaRepository;
import com.cleanarchgame.application.fakes.FakePartidaRepository;
import com.cleanarchgame.application.fakes.FakeSesionRepository;
import com.cleanarchgame.application.fakes.GeneradorDeTokensFalso;
import com.cleanarchgame.application.fakes.HasheadorFalso;
import com.cleanarchgame.application.vista.VistaPartidaAssembler;
import com.cleanarchgame.application.vista.VistaSesion;
import com.cleanarchgame.domain.Cuenta;
import com.cleanarchgame.domain.DatoInvalidoException;
import com.cleanarchgame.domain.Fixtures;
import com.cleanarchgame.domain.Partida;
import com.cleanarchgame.domain.Sesion;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CuentasUseCasesTest {

    private static final Instant AHORA = Instant.parse("2026-11-30T12:00:00Z");
    private static final String CLAVE = "una-clave-segura";
    private static final String CREDENCIALES_INVALIDAS = "Apodo o contraseña incorrectos";
    private static final String APODO_EN_USO = "Ese apodo ya está en uso. Probá con otro.";
    private static final CredencialesDeAdmin ADMIN = new CredencialesDeAdmin("jefa", "una-clave-larga-123");

    private FakeCuentaRepository cuentas;
    private FakePartidaRepository partidas;
    private FakeSesionRepository sesiones;
    private HasheadorFalso hasheador;
    private RegistrarJugadorUseCase registrar;
    private IniciarSesionUseCase entrar;
    private ResolverSesionUseCase resolver;
    private CerrarSesionUseCase cerrar;
    private IniciarCombateUseCase iniciarCombate;
    private PrepararAdminUseCase prepararAdmin;

    @BeforeEach
    void preparar() {
        armar(Optional.of(ADMIN));
    }

    private void armar(Optional<CredencialesDeAdmin> admin) {
        cuentas = new FakeCuentaRepository();
        partidas = new FakePartidaRepository();
        sesiones = new FakeSesionRepository();
        hasheador = new HasheadorFalso();
        GeneradorDeTokensFalso tokens = new GeneradorDeTokensFalso();
        Clock reloj = Clock.fixed(AHORA, ZoneOffset.UTC);
        FakeCalabozoRepository calabozos = new FakeCalabozoRepository(Fixtures.calabozo(1), Fixtures.calabozo(2));
        VistaPartidaAssembler assembler =
                new VistaPartidaAssembler(calabozos, "https://github.com/ejemplo/the-clean-arch-game");
        registrar = new RegistrarJugadorUseCase(cuentas, partidas, sesiones, hasheador, tokens, admin, reloj,
                assembler);
        entrar = new IniciarSesionUseCase(cuentas, partidas, sesiones, hasheador, tokens, admin, reloj, assembler);
        resolver = new ResolverSesionUseCase(sesiones, tokens, admin, reloj);
        cerrar = new CerrarSesionUseCase(sesiones, tokens);
        iniciarCombate = new IniciarCombateUseCase(partidas, calabozos, ids -> ids, assembler);
        prepararAdmin = new PrepararAdminUseCase(sesiones, cuentas, admin);
    }

    private Cuenta cuenta(String apodoNormalizado) {
        return cuentas.buscarPorApodo(apodoNormalizado).orElseThrow();
    }

    private void noSeGuardoNada() {
        assertThat(cuentas.todas()).isEmpty();
        assertThat(partidas.guardados()).isZero();
        assertThat(sesiones.todas()).isEmpty();
    }

    // --- Registrar

    @Test
    void registrar_crea_cuenta_partida_y_sesion() {
        VistaSesion vista = registrar.ejecutar("Lucas", CLAVE);

        assertThat(vista.token()).isEqualTo("token-1");
        assertThat(vista.rol()).isEqualTo("JUGADOR");
        assertThat(vista.partida().apodo()).isEqualTo("Lucas");
        assertThat(vista.partida().calabozo().numero()).isEqualTo(1);
        Cuenta cuenta = cuenta("lucas");
        assertThat(cuenta.apodo()).isEqualTo("Lucas");
        assertThat(cuenta.hashDeContrasena()).isEqualTo("hash:" + CLAVE);
        assertThat(cuenta.creadaEn()).isEqualTo(AHORA);
        assertThat(partidas.buscar(cuenta.jugadorId())).isPresent();
        // Del token se guarda solo el hash.
        assertThat(sesiones.todas()).extracting(Sesion::hashDeToken).containsExactly("h(token-1)");
        Sesion sesion = sesiones.buscar("h(token-1)").orElseThrow();
        assertThat(sesion.jugadorId()).isEqualTo(cuenta.jugadorId());
        assertThat(sesion.esAdmin()).isFalse();
        assertThat(sesion.venceEn()).isEqualTo(AHORA.plus(Duration.ofDays(30)));
    }

    @Test
    void registrar_con_apodo_tomado_en_otra_capitalizacion_falla_y_no_guarda_nada() {
        registrar.ejecutar("Lucas", CLAVE);

        assertThatThrownBy(() -> registrar.ejecutar("lUCAS", "otra-clave-larga"))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage(APODO_EN_USO);

        assertThat(cuentas.todas()).hasSize(1);
        assertThat(cuenta("lucas").hashDeContrasena()).isEqualTo("hash:" + CLAVE);
        assertThat(partidas.guardados()).isEqualTo(1);
        assertThat(sesiones.todas()).hasSize(1);
    }

    @Test
    void registrar_el_apodo_del_admin_falla() {
        assertThatThrownBy(() -> registrar.ejecutar(" JEFA ", CLAVE))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage(APODO_EN_USO);

        noSeGuardoNada();
    }

    @Test
    void registrar_con_contrasena_corta_no_guarda_nada() {
        assertThatThrownBy(() -> registrar.ejecutar("Lucas", "corta"))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("La contraseña debe tener entre 8 y 64 caracteres");

        noSeGuardoNada();
    }

    // --- Entrar

    @Test
    void entrar_con_espacios_y_otra_capitalizacion_devuelve_la_misma_partida() {
        registrar.ejecutar("Lucas", CLAVE);
        UUID jugadorId = cuenta("lucas").jugadorId();
        iniciarCombate.ejecutar(jugadorId, "m1");

        VistaSesion vista = entrar.ejecutar("  LUCAS ", CLAVE);

        assertThat(vista.rol()).isEqualTo("JUGADOR");
        assertThat(vista.token()).isEqualTo("token-2");
        assertThat(vista.partida().apodo()).isEqualTo("Lucas");
        assertThat(vista.partida().combate().enemigoId()).isEqualTo("m1");
        assertThat(sesiones.buscar("h(token-2)").orElseThrow().jugadorId()).isEqualTo(jugadorId);
    }

    @Test
    void entrar_con_apodo_inexistente_y_con_contrasena_mala_fallan_igual() {
        registrar.ejecutar("Lucas", CLAVE);
        sesiones.guardar(Sesion.deJugador("h(vencida)", cuenta("lucas").jugadorId(), AHORA.minus(Duration.ofDays(30))));

        int antes = hasheador.llamadasACoincide();
        Throwable inexistente = catchThrowable(() -> entrar.ejecutar("Nadie", CLAVE));
        int trasElInexistente = hasheador.llamadasACoincide();
        Throwable claveMala = catchThrowable(() -> entrar.ejecutar("Lucas", "otra-clave-larga"));

        assertThat(inexistente).isExactlyInstanceOf(CredencialesInvalidasException.class)
                .hasMessage(CREDENCIALES_INVALIDAS);
        assertThat(claveMala).isExactlyInstanceOf(CredencialesInvalidasException.class)
                .hasMessage(CREDENCIALES_INVALIDAS);
        // El apodo que no existe también hace el trabajo de un hash: no se lo delata por lo que tarda.
        assertThat(trasElInexistente - antes).isEqualTo(1);
        assertThat(hasheador.llamadasACoincide() - trasElInexistente).isEqualTo(1);
        // Un intento fallido no abre sesión ni barre las vencidas.
        assertThat(sesiones.todas()).extracting(Sesion::hashDeToken)
                .containsExactlyInAnyOrder("h(token-1)", "h(vencida)");
    }

    @Test
    void entrar_con_apodo_nulo_en_blanco_o_de_mas_de_20_falla_como_uno_inexistente() {
        for (String apodo : Arrays.asList(null, "   ", "a".repeat(21))) {
            int antes = hasheador.llamadasACoincide();

            assertThatThrownBy(() -> entrar.ejecutar(apodo, CLAVE))
                    .as("apodo %s", apodo)
                    .isExactlyInstanceOf(CredencialesInvalidasException.class)
                    .hasMessage(CREDENCIALES_INVALIDAS);
            assertThat(hasheador.llamadasACoincide() - antes).as("apodo %s", apodo).isEqualTo(1);
        }
        assertThat(sesiones.todas()).isEmpty();
    }

    @Test
    void entrar_con_contrasena_nula_o_de_mas_de_64_falla_sin_hashear() {
        registrar.ejecutar("Lucas", CLAVE);
        int antes = hasheador.llamadasACoincide();

        for (String apodo : Arrays.asList("Lucas", "Nadie", "jefa")) {
            for (String contrasena : Arrays.asList(null, "a".repeat(65))) {
                assertThatThrownBy(() -> entrar.ejecutar(apodo, contrasena))
                        .as("apodo %s", apodo)
                        .isExactlyInstanceOf(CredencialesInvalidasException.class)
                        .hasMessage(CREDENCIALES_INVALIDAS);
            }
        }

        assertThat(hasheador.llamadasACoincide()).isEqualTo(antes);
        assertThat(sesiones.todas()).hasSize(1);
    }

    @Test
    void entrar_como_admin_da_rol_admin_sin_partida_y_sesion_de_12_horas() {
        VistaSesion vista = entrar.ejecutar(" Jefa ", "una-clave-larga-123");

        assertThat(vista.rol()).isEqualTo("ADMIN");
        assertThat(vista.partida()).isNull();
        assertThat(vista.token()).isEqualTo("token-1");
        Sesion sesion = sesiones.buscar("h(token-1)").orElseThrow();
        assertThat(sesion.esAdmin()).isTrue();
        assertThat(sesion.jugadorId()).isNull();
        assertThat(sesion.creadaEn()).isEqualTo(AHORA);
        assertThat(sesion.venceEn()).isEqualTo(AHORA.plus(Duration.ofHours(12)));
        assertThat(hasheador.llamadasACoincide()).isZero();
    }

    @Test
    void entrar_como_admin_con_otra_contrasena_falla_igual_y_no_abre_sesion() {
        sesiones.guardar(Sesion.deAdmin("h(admin-vencida)", AHORA.minus(Duration.ofHours(12))));

        assertThatThrownBy(() -> entrar.ejecutar("jefa", "una-clave-larga-124"))
                .isExactlyInstanceOf(CredencialesInvalidasException.class)
                .hasMessage(CREDENCIALES_INVALIDAS);

        assertThat(sesiones.todas()).extracting(Sesion::hashDeToken).containsExactly("h(admin-vencida)");
    }

    @Test
    void entrar_como_admin_tambien_limpia_las_vencidas() {
        registrar.ejecutar("Lucas", CLAVE);
        UUID lucas = cuenta("lucas").jugadorId();
        sesiones.guardar(Sesion.deJugador("h(vencida-de-lucas)", lucas, AHORA.minus(Duration.ofDays(30))));
        sesiones.guardar(Sesion.deAdmin("h(admin-vencida)", AHORA.minus(Duration.ofHours(12))));
        sesiones.guardar(Sesion.deAdmin("h(admin-vigente)", AHORA.minus(Duration.ofHours(11))));

        entrar.ejecutar("jefa", ADMIN.contrasena());

        assertThat(sesiones.todas()).extracting(Sesion::hashDeToken)
                .containsExactlyInAnyOrder("h(token-1)", "h(token-2)", "h(admin-vigente)");
    }

    @Test
    void con_admin_configurado_su_apodo_no_entra_a_una_cuenta_aunque_exista() {
        // Una cuenta que alguien registró antes de que se configurara un admin con ese apodo.
        UUID jugadorId = UUID.randomUUID();
        cuentas.guardar(Cuenta.nueva(jugadorId, "Jefa", "hash:" + CLAVE, AHORA));
        partidas.precargar(Partida.nueva(jugadorId, "Jefa"));

        assertThatThrownBy(() -> entrar.ejecutar("Jefa", CLAVE))
                .isExactlyInstanceOf(CredencialesInvalidasException.class);

        assertThat(sesiones.todas()).isEmpty();
    }

    @Test
    void ni_el_admin_entra_con_una_contrasena_de_mas_de_64_y_ni_se_compara() {
        // Aunque la configuración la tuviera, una contraseña de más de 64 no entra: la regla es la misma para todos.
        String larga = "x".repeat(65);
        armar(Optional.of(new CredencialesDeAdmin("jefa", larga)));

        assertThatThrownBy(() -> entrar.ejecutar("jefa", larga))
                .isExactlyInstanceOf(CredencialesInvalidasException.class)
                .hasMessage(CREDENCIALES_INVALIDAS);

        assertThat(hasheador.llamadasACoincide()).isZero();
        assertThat(sesiones.todas()).isEmpty();
    }

    @Test
    void el_admin_entra_con_una_contrasena_de_64() {
        String justa = "x".repeat(64);
        armar(Optional.of(new CredencialesDeAdmin("jefa", justa)));

        assertThat(entrar.ejecutar("jefa", justa).rol()).isEqualTo("ADMIN");
    }

    @Test
    void entrar_con_un_apodo_con_caracteres_que_no_se_pueden_usar_falla_como_uno_inexistente() {
        // Ninguna cuenta puede tener esos caracteres: no es un dato inválido (400), es un apodo que no existe.
        registrar.ejecutar("Lucas", CLAVE);

        for (String apodo : List.of("Lu\u200Bcas", "\u00A0Lucas", "Lucas\u00A0", "Lu\tcas", "je\u200Bfa")) {
            int antes = hasheador.llamadasACoincide();

            assertThatThrownBy(() -> entrar.ejecutar(apodo, CLAVE))
                    .as("apodo %s", apodo.codePoints().boxed().toList())
                    .isExactlyInstanceOf(CredencialesInvalidasException.class)
                    .hasMessage(CREDENCIALES_INVALIDAS);
            assertThat(hasheador.llamadasACoincide() - antes).as("apodo %s", apodo).isEqualTo(1);
        }
        assertThat(sesiones.todas()).hasSize(1);
    }

    @Test
    void sin_admin_configurado_ese_apodo_es_un_jugador_cualquiera() {
        armar(Optional.empty());
        registrar.ejecutar("Jefa", CLAVE);

        VistaSesion vista = entrar.ejecutar("jefa", CLAVE);

        assertThat(vista.rol()).isEqualTo("JUGADOR");
        assertThat(vista.partida().apodo()).isEqualTo("Jefa");
        assertThatThrownBy(() -> entrar.ejecutar("jefa", ADMIN.contrasena()))
                .isExactlyInstanceOf(CredencialesInvalidasException.class);
    }

    @Test
    void entrar_limpia_todas_las_sesiones_vencidas_y_conserva_las_vigentes() {
        registrar.ejecutar("Lucas", CLAVE);
        registrar.ejecutar("Ana", CLAVE);
        UUID lucas = cuenta("lucas").jugadorId();
        UUID ana = cuenta("ana").jugadorId();
        // Abierta hace 30 días justos: vence en este instante.
        sesiones.guardar(Sesion.deJugador("h(vencida-de-lucas)", lucas, AHORA.minus(Duration.ofDays(30))));
        sesiones.guardar(Sesion.deJugador("h(vigente-de-lucas)", lucas, AHORA.minus(Duration.ofDays(29))));
        sesiones.guardar(Sesion.deJugador("h(vencida-de-ana)", ana, AHORA.minus(Duration.ofDays(31))));
        sesiones.guardar(Sesion.deJugador("h(vigente-de-ana)", ana, AHORA.minus(Duration.ofDays(1))));
        sesiones.guardar(Sesion.deAdmin("h(admin-vencida)", AHORA.minus(Duration.ofHours(12))));
        sesiones.guardar(Sesion.deAdmin("h(admin-vigente)", AHORA.minus(Duration.ofHours(11))));

        entrar.ejecutar("Lucas", CLAVE);

        assertThat(sesiones.todas()).extracting(Sesion::hashDeToken).containsExactlyInAnyOrder(
                "h(token-1)", "h(token-2)", "h(token-3)", "h(vigente-de-lucas)", "h(vigente-de-ana)",
                "h(admin-vigente)");
    }

    // --- Resolver y cerrar

    @Test
    void resolver_un_token_vigente_devuelve_la_identidad() {
        String delJugador = registrar.ejecutar("Lucas", CLAVE).token();
        String delAdmin = entrar.ejecutar("jefa", ADMIN.contrasena()).token();

        assertThat(resolver.ejecutar(delJugador)).isEqualTo(new Identidad(cuenta("lucas").jugadorId(), false));
        assertThat(resolver.ejecutar(delAdmin)).isEqualTo(new Identidad(null, true));
    }

    @Test
    void resolver_un_token_vencido_lanza() {
        registrar.ejecutar("Lucas", CLAVE);
        // Abierta hace 30 días justos: vence en este instante.
        sesiones.guardar(Sesion.deJugador("h(vencido)", cuenta("lucas").jugadorId(),
                AHORA.minus(Duration.ofDays(30))));
        List<Sesion> antes = sesiones.todas();

        assertThatThrownBy(() -> resolver.ejecutar("vencido"))
                .isExactlyInstanceOf(SesionInvalidaException.class)
                .hasMessage("Tu sesión terminó. Volvé a entrar.");

        // No borra nada: lo que haga se desharía junto con la transacción, que termina en la excepción.
        assertThat(sesiones.todas()).containsExactlyInAnyOrderElementsOf(antes);
    }

    @Test
    void una_sesion_de_admin_no_resuelve_si_ya_no_hay_admin_configurado() {
        armar(Optional.empty());
        // Abierta hace un rato, cuando el servidor todavía tenía un admin configurado.
        sesiones.guardar(Sesion.deAdmin("h(del-admin)", AHORA.minus(Duration.ofHours(1))));

        assertThatThrownBy(() -> resolver.ejecutar("del-admin"))
                .isExactlyInstanceOf(SesionInvalidaException.class)
                .hasMessage("Tu sesión terminó. Volvé a entrar.");
    }

    @Test
    void resolver_un_token_desconocido_vacio_o_null_lanza() {
        registrar.ejecutar("Lucas", CLAVE);

        for (String token : Arrays.asList("inventado", "", "   ", null)) {
            assertThatThrownBy(() -> resolver.ejecutar(token))
                    .as("token %s", token)
                    .isExactlyInstanceOf(SesionInvalidaException.class);
        }
        assertThat(sesiones.todas()).hasSize(1);
    }

    @Test
    void cerrar_sesion_borra_solo_esa() {
        String primera = registrar.ejecutar("Lucas", CLAVE).token();
        String segunda = entrar.ejecutar("Lucas", CLAVE).token();

        cerrar.ejecutar(primera);

        assertThatThrownBy(() -> resolver.ejecutar(primera)).isExactlyInstanceOf(SesionInvalidaException.class);
        assertThat(resolver.ejecutar(segunda).jugadorId()).isEqualTo(cuenta("lucas").jugadorId());
        // Un token desconocido no hace nada.
        assertThatCode(() -> cerrar.ejecutar("inventado")).doesNotThrowAnyException();
        assertThatCode(() -> cerrar.ejecutar(null)).doesNotThrowAnyException();
        assertThat(sesiones.todas()).extracting(Sesion::hashDeToken).containsExactly("h(token-2)");
    }

    // --- Al arrancar

    @Test
    void al_arrancar_se_cierran_todas_las_sesiones_de_admin_y_quedan_las_de_los_jugadores() {
        registrar.ejecutar("Lucas", CLAVE);
        // Abiertas antes de reiniciar, quizás con una contraseña de admin que ya no es la de la configuración.
        sesiones.guardar(Sesion.deAdmin("h(admin-vigente)", AHORA.minus(Duration.ofHours(1))));
        sesiones.guardar(Sesion.deAdmin("h(admin-vencida)", AHORA.minus(Duration.ofHours(12))));

        Optional<String> apodoTomado = prepararAdmin.ejecutar();

        assertThat(apodoTomado).isEmpty();
        assertThat(sesiones.todas()).extracting(Sesion::hashDeToken).containsExactly("h(token-1)");
    }

    @Test
    void al_arrancar_devuelve_el_apodo_de_la_cuenta_que_tiene_el_del_admin() {
        // Una cuenta que alguien registró antes de que se configurara un admin con ese apodo.
        cuentas.guardar(Cuenta.nueva(UUID.randomUUID(), "JeFa", "hash:" + CLAVE, AHORA));

        assertThat(prepararAdmin.ejecutar()).contains("JeFa");
    }

    @Test
    void sin_admin_configurado_al_arrancar_igual_se_cierran_sus_sesiones_y_no_hay_apodo_que_avisar() {
        armar(Optional.empty());
        cuentas.guardar(Cuenta.nueva(UUID.randomUUID(), "Jefa", "hash:" + CLAVE, AHORA));
        sesiones.guardar(Sesion.deAdmin("h(admin-de-antes)", AHORA.minus(Duration.ofHours(1))));

        assertThat(prepararAdmin.ejecutar()).isEmpty();
        assertThat(sesiones.todas()).isEmpty();
    }

    // --- Credenciales del admin

    @Test
    void las_credenciales_del_admin_guardan_el_apodo_normalizado() {
        assertThat(new CredencialesDeAdmin("  Jefa ", "una-clave-larga-123").apodo()).isEqualTo("jefa");
    }

    @Test
    void las_credenciales_del_admin_rechazan_apodo_nulo_o_largo_de_mas_y_contrasena_nula() {
        assertThatThrownBy(() -> new CredencialesDeAdmin(null, "una-clave-larga-123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("El apodo no puede ser nulo");
        assertThatThrownBy(() -> new CredencialesDeAdmin("a".repeat(21), "una-clave-larga-123"))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("El apodo debe tener entre 1 y 20 caracteres");
        assertThatThrownBy(() -> new CredencialesDeAdmin("jefa", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("La contraseña del administrador no puede ser nula");
    }

    // --- Secretos fuera de los logs

    @Test
    void ni_las_credenciales_del_admin_ni_la_vista_de_sesion_muestran_secretos_al_imprimirse() {
        VistaSesion vista = registrar.ejecutar("Lucas", CLAVE);

        assertThat(ADMIN.toString()).contains("jefa").doesNotContain("una-clave-larga-123");
        assertThat(vista.toString()).contains("JUGADOR", "Lucas").doesNotContain("token-1");
    }
}
