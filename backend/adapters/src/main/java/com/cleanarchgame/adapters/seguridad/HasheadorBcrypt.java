package com.cleanarchgame.adapters.seguridad;

import com.cleanarchgame.application.port.HasheadorDeContrasenas;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.regex.Pattern;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Hashea contraseñas con bcrypt (costo 10). Bcrypt solo lee los primeros 72 bytes de su entrada, y una contraseña
 * válida de 64 caracteres puede pasarlos (acentos, emojis); por eso la clave se condensa antes con SHA-256 y se pasa
 * a bcrypt en Base64 (44 caracteres ASCII): así cuenta toda la clave.
 */
@Component
public class HasheadorBcrypt implements HasheadorDeContrasenas {

    private static final Pattern FORMA_DE_HASH = Pattern.compile("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}");

    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder(10);

    @Override
    public String hashear(String clave) {
        return bcrypt.encode(condensar(clave));
    }

    @Override
    public boolean coincide(String clave, String hash) {
        // Se descarta antes lo que no tiene forma de hash bcrypt: así el encoder no registra advertencias.
        if (clave == null || hash == null || !FORMA_DE_HASH.matcher(hash).matches()) {
            return false;
        }
        try {
            return bcrypt.matches(condensar(clave), hash);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static String condensar(String clave) {
        try {
            byte[] resumen = MessageDigest.getInstance("SHA-256").digest(clave.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(resumen);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no está disponible en esta JVM", e);
        }
    }
}
