package com.cleanarchgame.adapters.seguridad;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class HasheadorBcryptTest {

    private final HasheadorBcrypt hasheador = new HasheadorBcrypt();

    @Test
    void la_clave_coincide_con_su_propio_hash_y_no_con_otra() {
        String hash = hasheador.hashear("clave-secreta");

        assertThat(hasheador.coincide("clave-secreta", hash)).isTrue();
        assertThat(hasheador.coincide("otra-clave", hash)).isFalse();
    }

    @Test
    void dos_hashes_de_la_misma_clave_son_distintos_pero_ambos_coinciden() {
        String uno = hasheador.hashear("clave-secreta");
        String otro = hasheador.hashear("clave-secreta");

        assertThat(uno).isNotEqualTo(otro);
        assertThat(hasheador.coincide("clave-secreta", otro)).isTrue();
    }

    @Test
    void el_hash_entra_en_la_columna() {
        assertThat(hasheador.hashear("x".repeat(64)).length()).isLessThanOrEqualTo(100);
    }

    @Test
    void un_hash_nulo_vacio_o_mal_formado_no_coincide_y_no_lanza() {
        assertThat(hasheador.coincide("clave", null)).isFalse();
        assertThat(hasheador.coincide("clave", "")).isFalse();
        assertThat(hasheador.coincide("clave", "esto-no-es-un-hash")).isFalse();
        assertThat(hasheador.coincide("clave", "$2a$10$corto")).isFalse();
    }

    @Test
    void dos_claves_de_64_emojis_que_comparten_los_primeros_72_bytes_no_se_confunden() {
        String base = "😀".repeat(18);
        String una = base + "😁".repeat(46);
        String otra = base + "😂".repeat(46);
        assertThat(una.codePointCount(0, una.length())).isEqualTo(64);
        assertThat(otra.codePointCount(0, otra.length())).isEqualTo(64);

        String hash = hasheador.hashear(una);

        assertThat(hasheador.coincide(una, hash)).isTrue();
        assertThat(hasheador.coincide(otra, hash)).isFalse();
    }

    @Test
    void una_clave_de_64_enies_coincide_con_su_hash() {
        String clave = "ñ".repeat(64);

        assertThat(hasheador.coincide(clave, hasheador.hashear(clave))).isTrue();
        assertThat(hasheador.coincide("ñ".repeat(63), hasheador.hashear(clave))).isFalse();
    }
}
