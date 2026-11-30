package com.cleanarchgame.application;

import com.cleanarchgame.application.port.CalabozoRepository;
import com.cleanarchgame.application.port.CuentaRepository;
import com.cleanarchgame.application.port.PartidaRepository;
import com.cleanarchgame.application.port.RegistroDeRondas;
import com.cleanarchgame.application.vista.VistaJugador;
import com.cleanarchgame.application.vista.VistaPaginaDeJugadores;
import com.cleanarchgame.domain.Apodo;
import com.cleanarchgame.domain.Cuenta;
import com.cleanarchgame.domain.Estadisticas;
import com.cleanarchgame.domain.Partida;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Lista a los jugadores por apodo, de a {@value #TAMANO_DE_PAGINA}, filtrando por un fragmento del apodo. Una cuenta
 * sin partida no se lista, así que una página puede traer menos de {@value #TAMANO_DE_PAGINA}.
 */
public class BuscarJugadoresUseCase {

    public static final int TAMANO_DE_PAGINA = 20;

    private final CuentaRepository cuentas;
    private final PartidaRepository partidas;
    private final RegistroDeRondas rondas;
    private final CalabozoRepository calabozos;

    public BuscarJugadoresUseCase(CuentaRepository cuentas, PartidaRepository partidas, RegistroDeRondas rondas,
            CalabozoRepository calabozos) {
        this.cuentas = cuentas;
        this.partidas = partidas;
        this.rondas = rondas;
        this.calabozos = calabozos;
    }

    /** @param buscar fragmento del apodo; null o vacío trae a todos. @param pagina desde 0; una negativa es la 0. */
    public VistaPaginaDeJugadores ejecutar(String buscar, int pagina) {
        int numero = Math.max(pagina, 0);
        List<Cuenta> encontradas = cuentas.buscarPorFragmento(fragmento(buscar), numero * TAMANO_DE_PAGINA,
                TAMANO_DE_PAGINA + 1);
        boolean haySiguiente = encontradas.size() > TAMANO_DE_PAGINA;
        List<VistaJugador> jugadores = new ArrayList<>();
        for (Cuenta cuenta : encontradas.stream().limit(TAMANO_DE_PAGINA).toList()) {
            vista(cuenta).ifPresent(jugadores::add);
        }
        return new VistaPaginaDeJugadores(jugadores, numero, haySiguiente);
    }

    private static String fragmento(String buscar) {
        if (buscar == null) {
            return "";
        }
        String normalizado = Apodo.normalizar(buscar);
        return normalizado.length() > Apodo.MAX ? normalizado.substring(0, Apodo.MAX) : normalizado;
    }

    private Optional<VistaJugador> vista(Cuenta cuenta) {
        return partidas.buscar(cuenta.jugadorId()).map(partida -> vista(cuenta, partida));
    }

    private VistaJugador vista(Cuenta cuenta, Partida partida) {
        Estadisticas estadisticas = EstadisticasDeJugador.de(cuenta.jugadorId(), rondas, calabozos);
        return new VistaJugador(cuenta.jugadorId().toString(), cuenta.apodo(), partida.calabozoActual(),
                partida.terminada(), estadisticas.total().porcentajeDeCriticos(),
                VerEstadisticasUseCase.iso(estadisticas.ultimaJugada()));
    }
}
