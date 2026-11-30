package com.cleanarchgame.application;

import com.cleanarchgame.application.port.CuentaRepository;
import com.cleanarchgame.application.port.HasheadorDeContrasenas;
import com.cleanarchgame.application.port.SesionRepository;
import com.cleanarchgame.domain.Contrasena;
import com.cleanarchgame.domain.Cuenta;
import java.util.UUID;

/** El administrador le pone una contraseña nueva a un jugador y le cierra todas las sesiones abiertas. */
public class ReiniciarContrasenaUseCase {

    private final CuentaRepository cuentas;
    private final SesionRepository sesiones;
    private final HasheadorDeContrasenas hasheador;

    public ReiniciarContrasenaUseCase(CuentaRepository cuentas, SesionRepository sesiones,
            HasheadorDeContrasenas hasheador) {
        this.cuentas = cuentas;
        this.sesiones = sesiones;
        this.hasheador = hasheador;
    }

    public void ejecutar(UUID jugadorId, String nueva) {
        Contrasena.validar(nueva);
        Cuenta cuenta = cuentas.buscar(jugadorId).orElseThrow(() -> NoEncontradoException.jugador(jugadorId));
        cuentas.guardar(cuenta.conContrasena(hasheador.hashear(nueva)));
        sesiones.borrarDe(jugadorId);
    }
}
