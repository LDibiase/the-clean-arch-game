package com.cleanarchgame.adapters.seguridad;

import com.cleanarchgame.application.port.GeneradorDeTokens;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.stereotype.Component;

/** Tokens de 32 bytes aleatorios (Base64 URL sin padding, 43 caracteres); de cada uno se guarda su SHA-256 en hex. */
@Component
public class GeneradorDeTokensSeguro implements GeneradorDeTokens {

    /** Más largo que cualquier token que emitimos: no vale la pena resumir basura de tamaño arbitrario. */
    private static final int LARGO_MAXIMO = 200;

    private final SecureRandom azar = new SecureRandom();

    @Override
    public String nuevo() {
        byte[] bytes = new byte[32];
        azar.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Con {@code null} o un token demasiado largo devuelve {@code ""}: ninguna sesión tiene ese hash. */
    @Override
    public String hashDe(String token) {
        if (token == null || token.length() > LARGO_MAXIMO) {
            return "";
        }
        try {
            byte[] resumen = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumen);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no está disponible en esta JVM", e);
        }
    }
}
