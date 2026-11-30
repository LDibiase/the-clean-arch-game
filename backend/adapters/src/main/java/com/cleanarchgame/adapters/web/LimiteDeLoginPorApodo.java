package com.cleanarchgame.adapters.web;

import com.cleanarchgame.adapters.web.LimitadorDePedidos.Consumo;
import com.cleanarchgame.application.CredencialesInvalidasException;
import com.cleanarchgame.domain.Apodo;
import java.util.function.Supplier;

/**
 * Cuántas veces se puede fallar el login de un mismo apodo, desde cualquier IP: el límite por IP frena a una conexión,
 * pero quien prueba contraseñas de un apodo desde muchas IPs lo agota igual. No vive en {@link LimiteDePedidosFilter}
 * porque solo cuentan los intentos fallidos, y eso se sabe después del login: uno exitoso no gasta, para que el dueño
 * del apodo no quede afuera por entrar seguido, y tampoco un error que no es de credenciales, para que una caída no
 * deje afuera a nadie.
 *
 * <p>Aun así, el intento se gasta antes de probar la contraseña, y se devuelve si el login no falló por credenciales.
 * Si se gastara recién al fallar, muchos intentos en paralelo encontrarían el balde lleno mientras el primero todavía
 * prueba la suya, y pasarían todos: con el gasto adelantado, nunca hay más intentos en curso que tokens.
 *
 * <p>Con el balde vacío ni siquiera se prueba la contraseña, aunque sea la buena: si no, el límite le diría al que
 * adivina cuándo acertó. La clave es el apodo como se compara ({@link Apodo#normalizar}), cortado al largo máximo de un
 * apodo: un texto más largo no es el apodo de nadie, y así la clave tiene un tamaño acotado. Sin apodo no hay a quién
 * limitar, y el login falla solo. El administrador no pasa por acá: ver {@link SesionController}.
 */
public class LimiteDeLoginPorApodo {

    private static final String MENSAJE = "Demasiados intentos para ese apodo. Esperá un rato y volvé a probar.";

    /** {@code null} si el límite está apagado. */
    private final LimitadorDePedidos limitador;

    public LimiteDeLoginPorApodo(LimitadorDePedidos limitador) {
        this.limitador = limitador;
    }

    /** Sin límite: con {@code juego.limite.habilitado=false}. */
    public static LimiteDeLoginPorApodo sinLimite() {
        return new LimiteDeLoginPorApodo(null);
    }

    /**
     * Toma un intento del apodo y hace el login; si el login falla por credenciales, el intento queda gastado, y si no,
     * se devuelve.
     *
     * @throws DemasiadosIntentosException si el apodo ya no tiene intentos; el login no se hace
     */
    public <T> T intentar(String apodo, Supplier<T> login) {
        if (limitador == null || apodo == null) {
            return login.get();
        }
        String clave = clave(apodo);
        Consumo consumo = limitador.consumir(clave);
        if (!consumo.permitido()) {
            throw new DemasiadosIntentosException(consumo.segundosParaReintentar());
        }
        boolean credencialesInvalidas = false;
        try {
            return login.get();
        } catch (CredencialesInvalidasException e) {
            credencialesInvalidas = true;
            throw e;
        } finally {
            if (!credencialesInvalidas) {
                limitador.devolver(clave);
            }
        }
    }

    private static String clave(String apodo) {
        String normalizado = Apodo.normalizar(apodo);
        return normalizado.length() > Apodo.MAX ? normalizado.substring(0, Apodo.MAX) : normalizado;
    }

    /** El apodo se quedó sin intentos: un 429 con {@code Retry-After}. */
    public static class DemasiadosIntentosException extends RuntimeException {

        private final long segundosParaReintentar;

        public DemasiadosIntentosException(long segundosParaReintentar) {
            super(MENSAJE);
            this.segundosParaReintentar = segundosParaReintentar;
        }

        public long segundosParaReintentar() {
            return segundosParaReintentar;
        }
    }
}
