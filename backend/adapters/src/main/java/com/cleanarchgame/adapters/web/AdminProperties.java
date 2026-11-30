package com.cleanarchgame.adapters.web;

import com.cleanarchgame.application.CredencialesDeAdmin;
import com.cleanarchgame.domain.Contrasena;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * El administrador del servidor ({@code juego.admin} en {@code application.yml}): no es una cuenta de la base, lo define
 * la configuración. Sin los dos valores no hay administrador y nadie entra como tal.
 *
 * @param apodo el apodo con el que entra ({@code JUEGO_ADMIN_APODO}); queda reservado para los jugadores
 * @param contrasena su contraseña ({@code JUEGO_ADMIN_CONTRASENA}), de entre {@value #LARGO_MINIMO_DE_CONTRASENA} y
 *     {@value Contrasena#MAX} caracteres
 */
@ConfigurationProperties("juego.admin")
public record AdminProperties(String apodo, String contrasena) {

    /** Más que la de un jugador: es una sola contraseña, sin límite por apodo, que abre los datos de todos. */
    static final int LARGO_MINIMO_DE_CONTRASENA = 12;

    private static final Logger LOG = LoggerFactory.getLogger(AdminProperties.class);

    /**
     * El administrador, o vacío si no hay uno válido. Si no se configuró ninguno de los dos valores, el servidor
     * simplemente no tiene administrador; si se configuró a medias o mal, además lo avisa en el log, una vez por cada
     * llamada, diciendo el motivo y nunca la contraseña. Una contraseña de más de {@value Contrasena#MAX} caracteres
     * tampoco vale: el login no acepta ninguna tan larga, así que con ella el administrador no podría entrar nunca.
     */
    public Optional<CredencialesDeAdmin> credenciales() {
        boolean sinApodo = apodo == null || apodo.isBlank();
        boolean sinContrasena = contrasena == null || contrasena.isBlank();
        if (sinApodo && sinContrasena) {
            return Optional.empty();
        }
        if (sinApodo || sinContrasena) {
            return sinAdmin("falta " + (sinApodo ? "JUEGO_ADMIN_APODO" : "JUEGO_ADMIN_CONTRASENA"));
        }
        if (contrasena.length() < LARGO_MINIMO_DE_CONTRASENA) {
            return sinAdmin("la contraseña (JUEGO_ADMIN_CONTRASENA) tiene menos de " + LARGO_MINIMO_DE_CONTRASENA
                    + " caracteres");
        }
        if (contrasena.length() > Contrasena.MAX) {
            return sinAdmin("la contraseña (JUEGO_ADMIN_CONTRASENA) tiene más de " + Contrasena.MAX + " caracteres");
        }
        try {
            return Optional.of(new CredencialesDeAdmin(apodo, contrasena));
        } catch (IllegalArgumentException e) {
            // El mensaje es el de la regla del apodo: no trae la contraseña.
            return sinAdmin("el apodo (JUEGO_ADMIN_APODO) no es válido: " + e.getMessage());
        }
    }

    private static Optional<CredencialesDeAdmin> sinAdmin(String motivo) {
        LOG.warn("No hay administrador: {}.", motivo);
        return Optional.empty();
    }

    /** Sin la contraseña, para que se pueda loguear sin filtrarla. */
    @Override
    public String toString() {
        return "AdminProperties[apodo=" + apodo + ", contrasena=***]";
    }
}
