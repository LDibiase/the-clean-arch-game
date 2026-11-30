package com.cleanarchgame.application;

import com.cleanarchgame.application.port.CuentaRepository;
import com.cleanarchgame.application.port.GeneradorDeTokens;
import com.cleanarchgame.application.port.HasheadorDeContrasenas;
import com.cleanarchgame.application.port.PartidaRepository;
import com.cleanarchgame.application.port.SesionRepository;
import com.cleanarchgame.application.vista.VistaPartidaAssembler;
import com.cleanarchgame.application.vista.VistaSesion;
import com.cleanarchgame.domain.Apodo;
import com.cleanarchgame.domain.Contrasena;
import com.cleanarchgame.domain.Cuenta;
import com.cleanarchgame.domain.Partida;
import com.cleanarchgame.domain.Sesion;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Entra con apodo y contraseña. El apodo se compara sin espacios en los bordes y sin distinguir mayúsculas: si es el
 * del administrador configurado, entra como administrador; si no, a la cuenta del jugador. Una contraseña de más de
 * {@value Contrasena#MAX} caracteres no entra, sea de quien sea. Al entrar, de paso, se barren todas las sesiones
 * vencidas, de cualquier jugador y del admin. Todo fallo da el mismo error, no borra nada, y un apodo que no existe
 * hace el mismo trabajo de hash que una contraseña mala: ni el mensaje ni lo que tarda dicen cuál de los dos falló.
 */
public class IniciarSesionUseCase {

    private static final String CREDENCIALES_INVALIDAS = "Apodo o contraseña incorrectos";

    private final CuentaRepository cuentas;
    private final PartidaRepository partidas;
    private final SesionRepository sesiones;
    private final HasheadorDeContrasenas hasheador;
    private final GeneradorDeTokens tokens;
    private final Optional<CredencialesDeAdmin> admin;
    private final Clock reloj;
    private final VistaPartidaAssembler assembler;
    /** Contra él se compara la contraseña cuando el apodo no existe, para que tarde lo mismo que una mala. */
    private final String hashSenuelo;

    public IniciarSesionUseCase(CuentaRepository cuentas, PartidaRepository partidas, SesionRepository sesiones,
            HasheadorDeContrasenas hasheador, GeneradorDeTokens tokens, Optional<CredencialesDeAdmin> admin,
            Clock reloj, VistaPartidaAssembler assembler) {
        this.cuentas = cuentas;
        this.partidas = partidas;
        this.sesiones = sesiones;
        this.hasheador = hasheador;
        this.tokens = tokens;
        this.admin = admin;
        this.reloj = reloj;
        this.assembler = assembler;
        this.hashSenuelo = hasheador.hashear(UUID.randomUUID().toString());
    }

    public VistaSesion ejecutar(String apodo, String contrasena) {
        // Ni una cuenta ni el admin tienen una contraseña más larga: la regla es la misma para todos, y así no se le da
        // a hashear ni a comparar un texto arbitrario.
        if (contrasena == null || contrasena.length() > Contrasena.MAX) {
            throw credencialesInvalidas();
        }
        Optional<String> normalizado = comparable(apodo);
        if (admin.isPresent() && normalizado.filter(admin.get()::esSuApodo).isPresent()) {
            return entrarComoAdmin(admin.get(), contrasena);
        }
        Optional<Cuenta> cuenta = normalizado.flatMap(cuentas::buscarPorApodo);
        boolean coincide = hasheador.coincide(contrasena, cuenta.map(Cuenta::hashDeContrasena).orElse(hashSenuelo));
        if (cuenta.isEmpty() || !coincide) {
            throw credencialesInvalidas();
        }
        return entrarComoJugador(cuenta.get());
    }

    /**
     * El apodo como se compara, o vacío si ninguna cuenta puede tenerlo: nulo, en blanco o largo de más. Uno con
     * caracteres que ninguna cuenta puede tener sigue de largo y no se encuentra, como uno que no existe.
     */
    private static Optional<String> comparable(String apodo) {
        if (apodo == null) {
            return Optional.empty();
        }
        String recortado = apodo.strip();
        if (recortado.isEmpty() || recortado.length() > Apodo.MAX) {
            return Optional.empty();
        }
        return Optional.of(Apodo.normalizar(recortado));
    }

    private VistaSesion entrarComoAdmin(CredencialesDeAdmin credenciales, String contrasena) {
        if (!credenciales.esSuContrasena(contrasena)) {
            throw credencialesInvalidas();
        }
        Instant ahora = reloj.instant();
        sesiones.borrarVencidas(ahora);
        String token = tokens.nuevo();
        sesiones.guardar(Sesion.deAdmin(tokens.hashDe(token), ahora));
        return VistaSesion.deAdmin(token);
    }

    private VistaSesion entrarComoJugador(Cuenta cuenta) {
        UUID jugadorId = cuenta.jugadorId();
        Partida partida = partidas.buscar(jugadorId).orElseThrow(() -> NoEncontradoException.jugador(jugadorId));
        Instant ahora = reloj.instant();
        sesiones.borrarVencidas(ahora);
        String token = tokens.nuevo();
        sesiones.guardar(Sesion.deJugador(tokens.hashDe(token), jugadorId, ahora));
        return VistaSesion.deJugador(token, assembler.ensamblar(partida));
    }

    private static CredencialesInvalidasException credencialesInvalidas() {
        return new CredencialesInvalidasException(CREDENCIALES_INVALIDAS);
    }
}
