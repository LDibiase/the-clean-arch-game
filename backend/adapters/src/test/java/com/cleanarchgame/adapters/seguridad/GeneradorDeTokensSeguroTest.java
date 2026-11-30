package com.cleanarchgame.adapters.seguridad;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class GeneradorDeTokensSeguroTest {

    private final GeneradorDeTokensSeguro generador = new GeneradorDeTokensSeguro();

    @Test
    void dos_tokens_nuevos_son_distintos_y_tienen_43_caracteres_url_safe() {
        String uno = generador.nuevo();
        String otro = generador.nuevo();

        assertThat(uno).isNotEqualTo(otro);
        assertThat(uno).matches("[A-Za-z0-9_-]{43}");
        assertThat(otro).matches("[A-Za-z0-9_-]{43}");
    }

    @Test
    void el_hash_es_estable_de_64_hex_en_minuscula_y_distinto_del_token() {
        String token = generador.nuevo();

        assertThat(generador.hashDe(token)).isEqualTo(generador.hashDe(token)).matches("[0-9a-f]{64}")
                .isNotEqualTo(token);
        assertThat(generador.hashDe(generador.nuevo())).isNotEqualTo(generador.hashDe(token));
    }

    @Test
    void el_hash_de_un_valor_conocido_es_sha256_en_hex() {
        assertThat(generador.hashDe("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void un_token_nulo_o_demasiado_largo_da_un_hash_que_no_existe() {
        assertThat(generador.hashDe(null)).isEmpty();
        assertThat(generador.hashDe("a".repeat(201))).isEmpty();
        assertThat(generador.hashDe("a".repeat(200))).hasSize(64);
    }
}
