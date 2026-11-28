-- Datos de ejemplo, los mismos para antes/ y despues/. Spring Boot los carga al arrancar.
-- Empieza borrando todo para poder correrse otra vez: el test de contrato lo corre antes de cada caso.

DELETE FROM boletin_materia;
DELETE FROM boletin;
DELETE FROM nota;
DELETE FROM alumno;
DELETE FROM materia;
DELETE FROM curso;

INSERT INTO curso (id, nombre) VALUES (1, '1.º A');

INSERT INTO materia (id, nombre, curso_id) VALUES
  (1, 'Matemática', 1),
  (2, 'Lengua', 1),
  (3, 'Ciencias Naturales', 1);

INSERT INTO alumno (id, nombre, curso_id) VALUES
  (1, 'Sofía Gómez', 1),
  (2, 'Tomás Pereyra', 1),
  (3, 'Valentina Ruiz', 1),
  (4, 'Mateo Fernández', 1);

INSERT INTO nota (alumno_id, materia_id, periodo, valor) VALUES
  -- Sofía, período 1: 7.00, 4.50 y 9.50
  (1, 1, 1, 7), (1, 1, 1, 8), (1, 1, 1, 6),
  (1, 2, 1, 4), (1, 2, 1, 5),
  (1, 3, 1, 9), (1, 3, 1, 10),
  -- Sofía, períodos 2 y 3 (no cuentan para el período 1): 10.00, 8.00 y 7.00; 8.50, 6.00 y 7.00
  (1, 1, 2, 10),
  (1, 2, 2, 8),
  (1, 3, 2, 7),
  (1, 1, 3, 8), (1, 1, 3, 9),
  (1, 2, 3, 6),
  (1, 3, 3, 7),
  -- Tomás, período 1, promedios que hay que redondear: 7.333 → 7.33, 6.666 → 6.67, 6.125 → 6.13
  (2, 1, 1, 7), (2, 1, 1, 7), (2, 1, 1, 8),
  (2, 2, 1, 6), (2, 2, 1, 7), (2, 2, 1, 7),
  (2, 3, 1, 6), (2, 3, 1, 6), (2, 3, 1, 6), (2, 3, 1, 6.50),
  -- Valentina, período 1, en el límite: 6.00 aprueba, 5.99 no
  (3, 1, 1, 5), (3, 1, 1, 7),
  (3, 2, 1, 5.98), (3, 2, 1, 6),
  (3, 3, 1, 8),
  -- Mateo, período 1: todavía no tiene notas de Ciencias Naturales
  (4, 1, 1, 8),
  (4, 2, 1, 6);
