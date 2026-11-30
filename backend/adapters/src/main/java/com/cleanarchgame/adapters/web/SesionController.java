package com.cleanarchgame.adapters.web;

import com.cleanarchgame.application.CerrarSesionUseCase;
import com.cleanarchgame.application.CredencialesDeAdmin;
import com.cleanarchgame.application.IniciarSesionUseCase;
import com.cleanarchgame.application.vista.VistaSesion;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Entrar y salir. Traduce HTTP a casos de uso y nada más: las reglas viven en el dominio y en la aplicación. */
@RestController
public class SesionController {

    /** Cuerpo de {@code POST /api/sesiones}. */
    public record LoginRequest(String apodo, String contrasena) {

        /** Sin la contraseña, para que se pueda loguear sin filtrarla. */
        @Override
        public String toString() {
            return "LoginRequest[apodo=" + apodo + ", contrasena=***]";
        }
    }

    private final IniciarSesionUseCase entrar;
    private final CerrarSesionUseCase cerrar;
    private final LimiteDeLoginPorApodo limitePorApodo;
    private final Optional<CredencialesDeAdmin> admin;
    private final UseCaseTransaccional transaccion;

    public SesionController(IniciarSesionUseCase entrar, CerrarSesionUseCase cerrar,
            LimiteDeLoginPorApodo limitePorApodo, Optional<CredencialesDeAdmin> admin,
            UseCaseTransaccional transaccion) {
        this.entrar = entrar;
        this.cerrar = cerrar;
        this.limitePorApodo = limitePorApodo;
        this.admin = admin;
        this.transaccion = transaccion;
    }

    /**
     * Los intentos fallidos de un apodo están limitados ({@link LimiteDeLoginPorApodo}), salvo los del administrador:
     * si no, cualquiera podría dejarlo afuera fallando a propósito con su apodo. Su contraseña es larga y la
     * protege el límite de intentos por IP.
     */
    @PostMapping("/api/sesiones")
    public VistaSesion entrar(@RequestBody LoginRequest cuerpo) {
        String apodo = Campos.requerido(cuerpo.apodo(), "apodo");
        String contrasena = Campos.requerido(cuerpo.contrasena(), "contrasena");
        if (admin.filter(credenciales -> credenciales.esSuApodo(apodo)).isPresent()) {
            return transaccion.ejecutar(() -> entrar.ejecutar(apodo, contrasena));
        }
        return limitePorApodo.intentar(apodo, () -> transaccion.ejecutar(() -> entrar.ejecutar(apodo, contrasena)));
    }

    /** Cierra la sesión del token. Sin token, o con uno que ya no existe, no hay nada que cerrar: también es 204. */
    @DeleteMapping("/api/sesiones/actual")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void salir(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        String token = SesionResolver.token(authorization);
        transaccion.ejecutar(() -> cerrar.ejecutar(token));
    }
}
