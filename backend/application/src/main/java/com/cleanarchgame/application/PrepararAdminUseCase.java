package com.cleanarchgame.application;

import com.cleanarchgame.application.port.CuentaRepository;
import com.cleanarchgame.application.port.SesionRepository;
import com.cleanarchgame.domain.Cuenta;
import java.util.Optional;

/**
 * Deja listo al administrador de la configuración cuando arranca el servidor. Cierra todas las sesiones de admin que
 * quedaron de antes, haya o no un administrador ahora: así, cambiar su contraseña y reiniciar le corta el acceso a
 * quien entró con la vieja. Y si hay un administrador y una cuenta de jugador ya tiene su apodo (se registró antes de
 * que se configurara), devuelve el apodo de esa cuenta, que no puede entrar mientras ese apodo sea del administrador.
 */
public class PrepararAdminUseCase {

    private final SesionRepository sesiones;
    private final CuentaRepository cuentas;
    private final Optional<CredencialesDeAdmin> admin;

    public PrepararAdminUseCase(SesionRepository sesiones, CuentaRepository cuentas,
            Optional<CredencialesDeAdmin> admin) {
        this.sesiones = sesiones;
        this.cuentas = cuentas;
        this.admin = admin;
    }

    /** El apodo de la cuenta que tiene el del administrador, o vacío si ninguna lo tiene o no hay administrador. */
    public Optional<String> ejecutar() {
        sesiones.borrarDeAdmin();
        return admin.flatMap(credenciales -> cuentas.buscarPorApodo(credenciales.apodo())).map(Cuenta::apodo);
    }
}
