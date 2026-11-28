package com.cleanarchgame.ejemplo.despues.adapters.web;

import com.cleanarchgame.ejemplo.despues.application.CerrarBoletinUseCase;
import com.cleanarchgame.ejemplo.despues.application.CerrarBoletinUseCase.BoletinCerrado;
import com.cleanarchgame.ejemplo.despues.application.CerrarBoletinUseCase.Pedido;
import com.cleanarchgame.ejemplo.despues.domain.PeriodoInvalidoException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Traduce HTTP al caso de uso y su resultado a JSON, y nada más. La transacción empieza y termina acá, en el borde:
 * el caso de uso no sabe que existe. Los rechazos los traduce a status {@link GlobalExceptionHandler}.
 */
@RestController
public class BoletinController {

    /** Cómo se ve un boletín cerrado en JSON. */
    public record BoletinCerradoDto(String alumno, int periodo, LocalDate fechaCierre, List<MateriaDto> materias) {

        static BoletinCerradoDto desde(BoletinCerrado cerrado) {
            List<MateriaDto> materias = cerrado.materias().stream()
                    .map(m -> new MateriaDto(m.materia(), m.promedio(), m.condicion().name()))
                    .toList();
            return new BoletinCerradoDto(cerrado.alumno(), cerrado.periodo(), cerrado.fechaCierre(), materias);
        }
    }

    public record MateriaDto(String materia, BigDecimal promedio, String condicion) {}

    private final CerrarBoletinUseCase cerrarBoletin;
    private final TransactionTemplate transaccion;

    public BoletinController(CerrarBoletinUseCase cerrarBoletin, TransactionTemplate transaccion) {
        this.cerrarBoletin = cerrarBoletin;
        this.transaccion = transaccion;
    }

    @PostMapping("/boletines/{alumnoId}/cierre")
    public BoletinCerradoDto cerrar(@PathVariable long alumnoId, @RequestParam(required = false) String periodo) {
        Pedido pedido = new Pedido(alumnoId, numeroDePeriodo(periodo));
        BoletinCerrado cerrado = transaccion.execute(estado -> cerrarBoletin.ejecutar(pedido));
        return BoletinCerradoDto.desde(cerrado);
    }

    /** El período llega como texto: si falta o no es un número, es tan inválido como el 4. */
    private static int numeroDePeriodo(String periodo) {
        try {
            return Integer.parseInt(periodo);
        } catch (NumberFormatException e) {
            throw new PeriodoInvalidoException();
        }
    }
}
