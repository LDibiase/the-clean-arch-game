package com.cleanarchgame.domain;

import java.util.List;

/** Puerto para ordenar los ids de hechizos; permite tests deterministas. */
public interface Barajador {
    List<String> barajar(List<String> ids);
}
