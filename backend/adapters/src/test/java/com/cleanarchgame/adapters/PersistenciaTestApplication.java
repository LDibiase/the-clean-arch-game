package com.cleanarchgame.adapters;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;

/**
 * Configuración mínima para los tests de slice: el módulo {@code adapters} no tiene aplicación propia (vive en
 * {@code bootstrap}). Al estar en el paquete raíz de los adapters, el auto-configuration encuentra las entities y
 * los repositories de Spring Data de cualquier subpaquete.
 */
@SpringBootConfiguration
@EnableAutoConfiguration
class PersistenciaTestApplication {
}
