package com.cleanarchgame.ejemplo.despues.adapters.persistence;

import com.cleanarchgame.ejemplo.despues.application.port.BoletinRepository;
import com.cleanarchgame.ejemplo.despues.domain.Alumno;
import com.cleanarchgame.ejemplo.despues.domain.Boletin;
import com.cleanarchgame.ejemplo.despues.domain.Materia;
import com.cleanarchgame.ejemplo.despues.domain.Nota;
import com.cleanarchgame.ejemplo.despues.domain.Periodo;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Adapter de persistencia: implementa el puerto con JdbcTemplate sobre las mismas tablas de siempre. El SQL y la
 * traducción entre filas y objetos del dominio viven acá, y en ningún otro lado.
 *
 * <p>No abre transacciones: quien llama al caso de uso abre una que envuelve el buscar y el guardar.
 */
public class BoletinJdbcRepository implements BoletinRepository {

    private final JdbcTemplate jdbc;

    public BoletinJdbcRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Boletin> buscar(long alumnoId, Periodo periodo) {
        List<Alumno> alumnos = jdbc.query("SELECT id, nombre FROM alumno WHERE id = ?",
                (fila, n) -> new Alumno(fila.getLong("id"), fila.getString("nombre")), alumnoId);
        if (alumnos.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Boletin(alumnos.get(0), periodo, notasPorMateria(alumnoId, periodo),
                fechaDeCierre(alumnoId, periodo)));
    }

    @Override
    public void guardar(Boletin boletin) {
        long alumnoId = boletin.alumno().id();
        int periodo = boletin.periodo().numero();
        jdbc.update("INSERT INTO boletin (alumno_id, periodo, fecha_cierre) VALUES (?, ?, ?)",
                alumnoId, periodo, boletin.fechaCierre().orElseThrow());
        boletin.promedios().forEach((materia, promedio) -> jdbc.update("""
                INSERT INTO boletin_materia (alumno_id, periodo, materia_id, promedio, condicion)
                VALUES (?, ?, ?, ?, ?)
                """, alumnoId, periodo, materia.id(), promedio.valor(), promedio.condicion().name()));
    }

    /** Todas las materias del curso del alumno, en orden, cada una con sus notas del período (o ninguna). */
    private Map<Materia, List<Nota>> notasPorMateria(long alumnoId, Periodo periodo) {
        Map<Materia, List<Nota>> notasPorMateria = new LinkedHashMap<>();
        jdbc.query("""
                SELECT m.id, m.nombre, n.valor
                FROM alumno a
                JOIN materia m ON m.curso_id = a.curso_id
                LEFT JOIN nota n ON n.materia_id = m.id AND n.alumno_id = a.id AND n.periodo = ?
                WHERE a.id = ?
                ORDER BY m.id, n.id
                """, fila -> {
            Materia materia = new Materia(fila.getLong("id"), fila.getString("nombre"));
            List<Nota> notas = notasPorMateria.computeIfAbsent(materia, m -> new ArrayList<>());
            BigDecimal valor = fila.getBigDecimal("valor");
            if (valor != null) {
                notas.add(new Nota(valor));
            }
        }, periodo.numero(), alumnoId);
        return notasPorMateria;
    }

    /** Cuándo se cerró el boletín, o {@code null} si todavía no se cerró. */
    private LocalDate fechaDeCierre(long alumnoId, Periodo periodo) {
        List<LocalDate> fechas = jdbc.query("SELECT fecha_cierre FROM boletin WHERE alumno_id = ? AND periodo = ?",
                (fila, n) -> fila.getObject("fecha_cierre", LocalDate.class), alumnoId, periodo.numero());
        return fechas.isEmpty() ? null : fechas.get(0);
    }
}
