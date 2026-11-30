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
import com.cleanarchgame.domain.DatoInvalidoException;
import com.cleanarchgame.domain.Partida;
import com.cleanarchgame.domain.Sesion;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Crea la cuenta de un jugador nuevo, con el id que genera el servidor: el apodo y el hash de su contraseña, su
 * partida en el calabozo 1 y una sesión abierta. El apodo no puede estar tomado, sin distinguir mayúsculas, ni ser
 * el del administrador.
 */
public class RegistrarJugadorUseCase {

    /**
     * Lo que se le dice al jugador si el apodo ya está tomado. Lo usa también el adapter de persistencia, para el caso
     * en el que otro registro lo toma a la vez: para el jugador es lo mismo.
     */
    public static final String APODO_EN_USO = "Ese apodo ya está en uso. Probá con otro.";

    private final CuentaRepository cuentas;
    private final PartidaRepository partidas;
    private final SesionRepository sesiones;
    private final HasheadorDeContrasenas hasheador;
    private final GeneradorDeTokens tokens;
    private final Optional<CredencialesDeAdmin> admin;
    private final Clock reloj;
    private final VistaPartidaAssembler assembler;

    public RegistrarJugadorUseCase(CuentaRepository cuentas, PartidaRepository partidas, SesionRepository sesiones,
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
    }

    public VistaSesion ejecutar(String apodo, String contrasena) {
        String recortado = Apodo.validar(apodo);
        Contrasena.validar(contrasena);
        if (esDelAdmin(recortado) || cuentas.buscarPorApodo(Apodo.normalizar(recortado)).isPresent()) {
            throw new DatoInvalidoException(APODO_EN_USO);
        }
        UUID jugadorId = UUID.randomUUID();
        Instant ahora = reloj.instant();
        Cuenta cuenta = Cuenta.nueva(jugadorId, recortado, hasheador.hashear(contrasena), ahora);
        Partida partida = Partida.nueva(jugadorId, recortado);
        cuentas.guardar(cuenta);
        partidas.guardar(partida);
        String token = tokens.nuevo();
        sesiones.guardar(Sesion.deJugador(tokens.hashDe(token), jugadorId, ahora));
        return VistaSesion.deJugador(token, assembler.ensamblar(partida));
    }

    private boolean esDelAdmin(String apodo) {
        return admin.filter(credenciales -> credenciales.esSuApodo(apodo)).isPresent();
    }
}
