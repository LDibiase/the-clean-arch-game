package com.cleanarchgame.domain;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public record Calabozo(int numero, String nombre, String introduccion, List<Enemigo> enemigos) {

    public Calabozo {
        Validacion.texto(nombre, "El nombre del calabozo " + numero);
        Validacion.texto(introduccion, "La introduccion del calabozo " + numero);
        Validacion.requerido(enemigos, "Los enemigos del calabozo " + numero);
        enemigos = List.copyOf(enemigos);
        if (enemigos.isEmpty()) {
            throw new IllegalArgumentException("El calabozo " + numero + " requiere al menos un enemigo");
        }
        Set<String> ids = new HashSet<>();
        for (Enemigo enemigo : enemigos) {
            if (!ids.add(enemigo.id())) {
                throw new IllegalArgumentException(
                        "El calabozo " + numero + " repite el id de enemigo " + enemigo.id());
            }
        }
        int ultimo = enemigos.size() - 1;
        for (int i = 0; i < ultimo; i++) {
            if (enemigos.get(i).tipo() != TipoEnemigo.MENOR) {
                throw new IllegalArgumentException(
                        "En el calabozo " + numero + " solo el ultimo enemigo puede ser boss: "
                                + enemigos.get(i).id());
            }
        }
        if (enemigos.get(ultimo).tipo() == TipoEnemigo.MENOR) {
            throw new IllegalArgumentException(
                    "El ultimo enemigo del calabozo " + numero + " debe ser BOSS o BOSS_FINAL");
        }
    }

    public Enemigo enemigo(String id) {
        return enemigos.stream()
                .filter(e -> e.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new ReglaVioladaException(
                        "El calabozo " + numero + " no tiene el enemigo " + id));
    }

    public boolean tieneEnemigo(String id) {
        return enemigos.stream().anyMatch(e -> e.id().equals(id));
    }

    public Enemigo boss() {
        return enemigos.get(enemigos.size() - 1);
    }

    /** Primer enemigo, en orden, que no esta en {@code vencidos}. */
    public Optional<Enemigo> siguienteA(Set<String> vencidos) {
        return enemigos.stream().filter(e -> !vencidos.contains(e.id())).findFirst();
    }
}
