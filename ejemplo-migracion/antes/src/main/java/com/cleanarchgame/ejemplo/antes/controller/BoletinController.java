package com.cleanarchgame.ejemplo.antes.controller;

import com.cleanarchgame.ejemplo.antes.model.Alumno;
import com.cleanarchgame.ejemplo.antes.model.Boletin;
import com.cleanarchgame.ejemplo.antes.model.Materia;
import com.cleanarchgame.ejemplo.antes.model.Nota;
import com.cleanarchgame.ejemplo.antes.service.BoletinService;
import com.cleanarchgame.ejemplo.antes.util.Utils;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Cierre del boletín de un alumno para un período. */
@RestController
@RequestMapping("/boletines")
public class BoletinController {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private BoletinService boletinService;

    @PostMapping("/{alumnoId}/cierre")
    @Transactional
    public ResponseEntity<Map<String, Object>> cerrarBoletin(
            @PathVariable Long alumnoId, @RequestParam(value = "periodo", required = false) String periodoParam) {
        Integer periodo = Utils.aEntero(periodoParam);
        if (periodo == null || periodo < 1 || periodo > 3) {
            return ResponseEntity.status(400)
                    .body(Utils.error("periodo_invalido", "El período tiene que ser 1, 2 o 3"));
        }

        List<Alumno> alumnos = jdbcTemplate.query("SELECT * FROM alumno WHERE id = ?",
                new BeanPropertyRowMapper<>(Alumno.class), alumnoId);
        if (alumnos.isEmpty()) {
            return ResponseEntity.status(404)
                    .body(Utils.error("alumno_inexistente", "No existe el alumno " + alumnoId));
        }
        Alumno alumno = alumnos.get(0);

        Integer cerrados = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM boletin WHERE alumno_id = ? AND periodo = ?", Integer.class, alumnoId, periodo);
        if (cerrados > 0) {
            return ResponseEntity.status(409)
                    .body(Utils.error("boletin_cerrado", "El boletín del período " + periodo + " ya está cerrado"));
        }

        Boletin boletin = new Boletin();
        boletin.setAlumnoId(alumnoId);
        boletin.setPeriodo(periodo);
        boletin.setFechaCierre(LocalDate.now());
        jdbcTemplate.update("INSERT INTO boletin (alumno_id, periodo, fecha_cierre) VALUES (?, ?, ?)",
                boletin.getAlumnoId(), boletin.getPeriodo(), boletin.getFechaCierre());

        List<Materia> materias = jdbcTemplate.query("SELECT * FROM materia WHERE curso_id = ? ORDER BY id",
                new BeanPropertyRowMapper<>(Materia.class), alumno.getCursoId());
        List<Map<String, Object>> filas = new ArrayList<>();
        for (Materia materia : materias) {
            List<Nota> notas = jdbcTemplate.query(
                    "SELECT * FROM nota WHERE alumno_id = ? AND materia_id = ? AND periodo = ? ORDER BY id",
                    new BeanPropertyRowMapper<>(Nota.class), alumnoId, materia.getId(), periodo);
            if (notas.isEmpty()) {
                TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
                return ResponseEntity.status(409).body(Utils.error("faltan_notas",
                        materia.getNombre() + " no tiene notas en el período " + periodo));
            }
            Map<String, Object> fila = boletinService.armarMateria(materia, notas);
            jdbcTemplate.update("INSERT INTO boletin_materia (alumno_id, periodo, materia_id, promedio, condicion) "
                            + "VALUES (?, ?, ?, ?, ?)",
                    alumnoId, periodo, materia.getId(), fila.get("promedio"), fila.get("condicion"));
            filas.add(fila);
        }

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("alumno", alumno.getNombre());
        respuesta.put("periodo", boletin.getPeriodo());
        respuesta.put("fechaCierre", Utils.formatearFecha(boletin.getFechaCierre()));
        respuesta.put("materias", filas);
        return ResponseEntity.ok(respuesta);
    }
}
