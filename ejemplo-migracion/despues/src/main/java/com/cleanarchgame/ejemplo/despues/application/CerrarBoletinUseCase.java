package com.cleanarchgame.ejemplo.despues.application;

import com.cleanarchgame.ejemplo.despues.application.port.BoletinRepository;
import com.cleanarchgame.ejemplo.despues.domain.Boletin;
import com.cleanarchgame.ejemplo.despues.domain.Condicion;
import com.cleanarchgame.ejemplo.despues.domain.Periodo;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Cierra el boletín de un alumno para un período. Coordina: busca el boletín, le pide que se cierre y lo guarda. Las
 * reglas son del boletín; HTTP, SQL, transacciones y Spring son de afuera.
 */
public class CerrarBoletinUseCase {

    /** Qué boletín cerrar. */
    public record Pedido(long alumnoId, int periodo) {}

    /** Lo que quedó: el promedio y la condición de cada materia, en el orden del curso. */
    public record BoletinCerrado(String alumno, int periodo, LocalDate fechaCierre, List<PromedioDeMateria> materias) {

        static BoletinCerrado de(Boletin boletin) {
            List<PromedioDeMateria> materias = new ArrayList<>();
            boletin.promedios().forEach((materia, promedio) -> materias.add(
                    new PromedioDeMateria(materia.nombre(), promedio.valor(), promedio.condicion())));
            return new BoletinCerrado(boletin.alumno().nombre(), boletin.periodo().numero(),
                    boletin.fechaCierre().orElseThrow(), materias);
        }
    }

    public record PromedioDeMateria(String materia, BigDecimal promedio, Condicion condicion) {}

    private final BoletinRepository boletines;
    private final Clock reloj;

    public CerrarBoletinUseCase(BoletinRepository boletines, Clock reloj) {
        this.boletines = boletines;
        this.reloj = reloj;
    }

    public BoletinCerrado ejecutar(Pedido pedido) {
        Periodo periodo = new Periodo(pedido.periodo());
        Boletin boletin = boletines.buscar(pedido.alumnoId(), periodo)
                .orElseThrow(() -> new AlumnoInexistenteException(pedido.alumnoId()));
        boletin.cerrar(LocalDate.now(reloj));
        boletines.guardar(boletin);
        return BoletinCerrado.de(boletin);
    }
}
