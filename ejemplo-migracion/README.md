# Ejemplo de migración: antes y después

Si llegaste hasta acá, venciste a El Monolito (o te trajo el mapa del tesoro desde El Controller Obeso). Esta carpeta
es una sola funcionalidad de la escuela, **cerrar el boletín de un alumno para un período**, escrita dos veces:

- [`antes/`](antes/src/main/java/com/cleanarchgame/ejemplo/antes): como suele estar escrito el código de un monolito
  Spring MVC. Un controller que hace todo, un service que calcula y arma el JSON a la vez, entidades con getters y
  setters y SQL en el medio.
- [`despues/`](despues/src/main/java/com/cleanarchgame/ejemplo/despues): la misma funcionalidad con las capas que
  enseña el juego: `domain`, `application` y `adapters`.

Las dos pasan el mismo test,
[`CierreDeBoletinContractTest`](contrato/src/main/java/com/cleanarchgame/ejemplo/contrato/CierreDeBoletinContractTest.java):
hacen exactamente lo mismo. `antes/` no está roto; funciona. La diferencia es lo que cuesta cambiarlo.

## La funcionalidad

`POST /boletines/{alumnoId}/cierre?periodo=1` cierra el boletín y devuelve cómo quedó cada materia:

```json
{
  "alumno": "Sofía Gómez",
  "periodo": 1,
  "fechaCierre": "2026-11-28",
  "materias": [
    { "materia": "Matemática", "promedio": 7.00, "condicion": "APROBADA" },
    { "materia": "Lengua", "promedio": 4.50, "condicion": "DESAPROBADA" },
    { "materia": "Ciencias Naturales", "promedio": 9.50, "condicion": "APROBADA" }
  ]
}
```

Las reglas:

- El promedio de cada materia es la media de sus notas del período, con dos decimales; la mitad se redondea hacia
  arriba (6.125 queda en 6.13).
- Una materia está aprobada con promedio 6 o más: 6.00 aprueba, 5.99 no.
- No se cierra si alguna materia del curso no tiene notas en el período: `409`.
- No se cierra un boletín que ya está cerrado: `409`.
- Si el alumno no existe, `404`. Si el período no es 1, 2 o 3 (o falta, o no es un número), `400`.
- Es todo o nada: si algo falla a mitad de camino, no queda nada guardado.

Los errores de estas reglas tienen la misma forma que en la API del juego:
`{"error": "faltan_notas", "mensaje": "Ciencias Naturales no tiene notas en el período 1"}`. Los códigos son
`periodo_invalido`, `alumno_inexistente`, `boletin_cerrado` y `faltan_notas`. Lo que no llega a ser un pedido de
cierre, como una ruta con un `alumnoId` que no es un número, recibe la respuesta por defecto de Spring, la misma en
las dos versiones.

## Cómo correrlo

Todo se corre desde la raíz del repositorio. Hace falta un JDK 21 o posterior en `JAVA_HOME`; Maven no, porque se usa
el wrapper del juego:

```bash
export JAVA_HOME=<tu JDK 21 o más nuevo>
```

Los tests de los tres módulos:

```bash
backend/mvnw -f ejemplo-migracion/pom.xml -q verify
```

Cada versión se levanta sola, con H2 en memoria y los datos de ejemplo recién cargados: lo que cierres se pierde al
apagarla. `antes/` escucha en el puerto 8081 y `despues/` en el 8082, así que pueden estar las dos arriba a la vez:

```bash
backend/mvnw -f ejemplo-migracion/pom.xml -q -pl antes -am compile spring-boot:run
backend/mvnw -f ejemplo-migracion/pom.xml -q -pl despues -am compile spring-boot:run
```

(`-am compile` compila también `contrato`, que los dos usan en sus tests; así no hace falta un `install`. Se apagan
con Ctrl+C.)

Para probarlas (con 8082 en lugar de 8081, las respuestas son las mismas):

```bash
curl -X POST "localhost:8081/boletines/1/cierre?periodo=1"    # 200: Sofía, 7.00, 4.50 y 9.50
curl -X POST "localhost:8081/boletines/1/cierre?periodo=1"    # 409 boletin_cerrado: ya lo cerraste
curl -X POST "localhost:8081/boletines/4/cierre?periodo=1"    # 409 faltan_notas
curl -X POST "localhost:8081/boletines/99/cierre?periodo=1"   # 404 alumno_inexistente
curl -X POST "localhost:8081/boletines/1/cierre?periodo=4"    # 400 periodo_invalido
curl -X POST "localhost:8081/boletines/1/cierre?periodo=uno"  # 400 periodo_invalido
```

El esquema y los datos de ejemplo viven una sola vez, en [`datos/`](datos), para las dos versiones:

| Alumno | Qué muestra |
|---|---|
| 1, Sofía Gómez | Cierra sin problemas: 7.00, 4.50 y 9.50. También tiene notas de los períodos 2 y 3. |
| 2, Tomás Pereyra | Promedios que hay que redondear: 7.33, 6.67 y 6.13. |
| 3, Valentina Ruiz | El límite: 6.00 aprueba y 5.99 no. |
| 4, Mateo Fernández | Le falta la nota de Ciencias Naturales: `409`. |

## Del antes al después en cinco pasos

Un paso por boss, del 1 al 5. Los fragmentos de código están copiados de los archivos reales:
[`ReadmeAlDiaTest`](contrato/src/test/java/com/cleanarchgame/ejemplo/contrato/ReadmeAlDiaTest.java) falla si alguno
deja de estar donde dice.

### 1. El Controller Obeso: el controller deja de hacer todo

**En `antes/`.**
[`controller/BoletinController`](antes/src/main/java/com/cleanarchgame/ejemplo/antes/controller/BoletinController.java)
tiene un método de 58 líneas que valida el período, busca al alumno con SQL, decide las dos reglas, inserta el
boletín, recorre las materias, le pide al service el promedio de cada una, las inserta, arma la respuesta y sostiene
la transacción.

<!-- fragmento: antes/src/main/java/com/cleanarchgame/ejemplo/antes/controller/BoletinController.java -->
```java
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
    // ... y sigue: "ya cerrado", los INSERT, el recorrido de las materias, la respuesta
```

**Qué duele.** El cierre solo existe como respuesta a un request. Si Dirección pide que corra solo a la noche, el job
no tiene a quién llamar sin fingir un request. Y para probar una regla del cierre (no cerrar dos veces, no cerrar con
notas faltantes) hay que levantar Spring y una base.

**El movimiento.** Cada cosa a su lugar: el controller traduce HTTP y delega, y el trabajo lo hace un caso de uso que
no sabe de HTTP.

**En `despues/`.**
[`adapters/web/BoletinController`](despues/src/main/java/com/cleanarchgame/ejemplo/despues/adapters/web/BoletinController.java)
tiene un método de tres líneas, y otro que convierte el período de texto a número. La forma del JSON también es cosa
suya: arma un `BoletinCerradoDto` a partir del resultado del caso de uso.

<!-- fragmento: despues/src/main/java/com/cleanarchgame/ejemplo/despues/adapters/web/BoletinController.java -->
```java
@PostMapping("/boletines/{alumnoId}/cierre")
public BoletinCerradoDto cerrar(@PathVariable long alumnoId, @RequestParam(required = false) String periodo) {
    Pedido pedido = new Pedido(alumnoId, numeroDePeriodo(periodo));
    BoletinCerrado cerrado = transaccion.execute(estado -> cerrarBoletin.ejecutar(pedido));
    return BoletinCerradoDto.desde(cerrado);
}
```

### 2. El Espectro Anémico: las reglas se mudan a `Boletin`

**En `antes/`.** [`model/Boletin`](antes/src/main/java/com/cleanarchgame/ejemplo/antes/model/Boletin.java) tiene tres
campos con getters y setters, y nada más: cualquiera lo arma y lo guarda. Las reglas son `if` en el controller, y
"ya cerrado" se revisa en un solo lugar, con un `SELECT COUNT(*)`:

<!-- fragmento: antes/src/main/java/com/cleanarchgame/ejemplo/antes/controller/BoletinController.java -->
```java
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
```

**Qué duele.** La próxima entrada que cierre boletines (el job nocturno, una importación) tiene que acordarse de
copiar los dos `if`. Si se olvida, en el mejor caso la frena la clave primaria de la tabla o una división por cero,
con un error que no dice qué regla se rompió. Y una nota es un `BigDecimal` suelto: que vaya de 1 a 10 lo sabe solo
la base.

**El movimiento.** Una entidad con comportamiento cuida lo suyo: `Boletin` sabe si se puede cerrar. Los valores con
reglas propias tienen su tipo: [`Nota`](despues/src/main/java/com/cleanarchgame/ejemplo/despues/domain/Nota.java)
(de 1 a 10) y [`Promedio`](despues/src/main/java/com/cleanarchgame/ejemplo/despues/domain/Promedio.java) (cómo se
redondea, siempre con dos decimales, y desde cuánto se aprueba).

**En `despues/`.**
[`domain/Boletin`](despues/src/main/java/com/cleanarchgame/ejemplo/despues/domain/Boletin.java). Toda entrada que
cierre un boletín pasa por `cerrar()`, así que no hay nada que acordarse de copiar, y
[`BoletinTest`](despues/src/test/java/com/cleanarchgame/ejemplo/despues/domain/BoletinTest.java) prueba las reglas sin
base y sin Spring.

<!-- fragmento: despues/src/main/java/com/cleanarchgame/ejemplo/despues/domain/Boletin.java -->
```java
public void cerrar(LocalDate fecha) {
    if (estaCerrado()) {
        throw new BoletinYaCerradoException(periodo);
    }
    notasPorMateria.forEach((materia, notas) -> {
        if (notas.isEmpty()) {
            throw new FaltanNotasException(materia, periodo);
        }
    });
    fechaCierre = fecha;
}
```

### 3. El Service de Mil Cabezas: un caso de uso, una intención

**En `antes/`.**
[`service/BoletinService`](antes/src/main/java/com/cleanarchgame/ejemplo/antes/service/BoletinService.java) calcula el
promedio de una materia, decide su condición y arma su pedazo del JSON, todo en el mismo método; el resto del JSON lo
arma el controller. El redondeo, que es una regla de la escuela, vive en
[`util/Utils`](antes/src/main/java/com/cleanarchgame/ejemplo/antes/util/Utils.java) con el nombre `dividir`. (En un
monolito de verdad, un service así suele tener cuarenta métodos más; acá quedan los dos que usa el cierre.)

<!-- fragmento: antes/src/main/java/com/cleanarchgame/ejemplo/antes/service/BoletinService.java -->
```java
public Map<String, Object> armarMateria(Materia materia, List<Nota> notas) {
    BigDecimal promedio = calcularPromedio(notas);
    Map<String, Object> fila = new LinkedHashMap<>();
    fila.put("materia", materia.getNombre());
    fila.put("promedio", promedio);
    fila.put("condicion", promedio.compareTo(new BigDecimal(6)) >= 0 ? "APROBADA" : "DESAPROBADA");
    return fila;
}
```

**Qué duele.** La intención "cerrar un boletín" está partida entre el controller y el service, y el `Map` de la
respuesta hace de modelo: el controller guarda en la base la condición que saca de ese `Map`
(`fila.get("condicion")`). Si la app de familias pide otro formato, cambiar el JSON toca el método que calcula.

**El movimiento.** Un caso de uso por intención, con el nombre que le da la escuela, su propia entrada (`Pedido`), su
propio resultado (`BoletinCerrado`) y solo los colaboradores que usa: el puerto y un reloj.

**En `despues/`.**
[`application/CerrarBoletinUseCase`](despues/src/main/java/com/cleanarchgame/ejemplo/despues/application/CerrarBoletinUseCase.java)
coordina y no decide nada: busca, le pide al boletín que se cierre y lo guarda.

<!-- fragmento: despues/src/main/java/com/cleanarchgame/ejemplo/despues/application/CerrarBoletinUseCase.java -->
```java
public BoletinCerrado ejecutar(Pedido pedido) {
    Periodo periodo = new Periodo(pedido.periodo());
    Boletin boletin = boletines.buscar(pedido.alumnoId(), periodo)
            .orElseThrow(() -> new AlumnoInexistenteException(pedido.alumnoId()));
    boletin.cerrar(LocalDate.now(reloj));
    boletines.guardar(boletin);
    return BoletinCerrado.de(boletin);
}
```

### 4. El Dragón de la Base de Datos: el puerto y la flecha

**En `antes/`.** El controller le habla a la base directamente, con `JdbcTemplate`, nombres de tablas y
`BeanPropertyRowMapper`, en el mismo método que decide las reglas:

<!-- fragmento: antes/src/main/java/com/cleanarchgame/ejemplo/antes/controller/BoletinController.java -->
```java
for (Materia materia : materias) {
    List<Nota> notas = jdbcTemplate.query(
            "SELECT * FROM nota WHERE alumno_id = ? AND materia_id = ? AND periodo = ? ORDER BY id",
            new BeanPropertyRowMapper<>(Nota.class), alumnoId, materia.getId(), periodo);
    // ...
    jdbcTemplate.update("INSERT INTO boletin_materia (alumno_id, periodo, materia_id, promedio, condicion) "
                    + "VALUES (?, ?, ?, ?, ?)",
            alumnoId, periodo, materia.getId(), fila.get("promedio"), fila.get("condicion"));
```

**Qué duele.** Las reglas dependen de las tablas: cambiar el esquema toca el cierre, y el cierre no se prueba sin una
base.

**El movimiento.** La regla de dependencia: el código apunta hacia adentro. El caso de uso declara a su lado la
interfaz que necesita, en palabras de la escuela, y afuera un adapter la implementa. `JdbcTemplate` se queda, a
propósito: lo que cambia es dónde vive, no la tecnología.

**En `despues/`.** El puerto,
[`application/port/BoletinRepository`](despues/src/main/java/com/cleanarchgame/ejemplo/despues/application/port/BoletinRepository.java):

<!-- fragmento: despues/src/main/java/com/cleanarchgame/ejemplo/despues/application/port/BoletinRepository.java -->
```java
public interface BoletinRepository {

    /**
     * El boletín del alumno en ese período, con todas las materias de su curso y sus notas. Vacío si el alumno no
     * existe.
     */
    Optional<Boletin> buscar(long alumnoId, Periodo periodo);

    /** Guarda un boletín recién cerrado: la fecha de cierre y el promedio y la condición de cada materia. */
    void guardar(Boletin boletin);
}
```

Y el adapter,
[`adapters/persistence/BoletinJdbcRepository`](despues/src/main/java/com/cleanarchgame/ejemplo/despues/adapters/persistence/BoletinJdbcRepository.java),
con el SQL y la traducción entre filas y objetos del dominio:

<!-- fragmento: despues/src/main/java/com/cleanarchgame/ejemplo/despues/adapters/persistence/BoletinJdbcRepository.java -->
```java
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
```

Que `guardar` escriba el promedio y la condición de cada materia es a propósito: son la foto oficial del boletín
cerrado, lo que se informó ese día, y no la copia guardada para leerse en lugar de calcularse que El Monolito cobra
como error porque se pone vieja.

La flecha va de `adapters` hacia `application`, nunca al revés: el caso de uso no sabe que hay una base, y
[`CerrarBoletinUseCaseTest`](despues/src/test/java/com/cleanarchgame/ejemplo/despues/application/CerrarBoletinUseCaseTest.java)
lo prueba con un puerto en memoria. Lo que no cruza ningún límite no lleva interfaz: `Promedio` es un record y nada
más. Cuenta la flecha, no la interfaz.

### 5. El Golem del Framework: Spring en el borde

**En `antes/`.** Spring está en todas partes: `@Autowired` en los campos, `@Transactional` en el controller y, como
las reglas devuelven un `ResponseEntity` en lugar de lanzar una excepción, hay que deshacer a mano el cierre que quedó
a medias:

<!-- fragmento: antes/src/main/java/com/cleanarchgame/ejemplo/antes/controller/BoletinController.java -->
```java
if (notas.isEmpty()) {
    TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
    return ResponseEntity.status(409).body(Utils.error("faltan_notas",
            materia.getNombre() + " no tiene notas en el período " + periodo));
}
```

**Qué duele.** La regla de negocio sabe de status HTTP y de la transacción de Spring. Probar las reglas del cierre es
levantar Spring, y un upgrade del framework toca el cierre.

**El movimiento.** El framework es un invitado del borde. El dominio y el caso de uso no llevan anotaciones
([`ArquitecturaTest`](despues/src/test/java/com/cleanarchgame/ejemplo/despues/ArquitecturaTest.java) lo vigila); la
configuración los arma con `@Bean` y les pasa lo que necesitan, el reloj incluido; la transacción la abre quien llama,
el controller, con un `TransactionTemplate`; y
[`GlobalExceptionHandler`](despues/src/main/java/com/cleanarchgame/ejemplo/despues/adapters/web/GlobalExceptionHandler.java)
traduce cada excepción del dominio y del caso de uso a su status: `409`, `404` o `400`.

**En `despues/`.** [`UseCaseConfig`](despues/src/main/java/com/cleanarchgame/ejemplo/despues/UseCaseConfig.java) es
el único lugar que hace los `new`:

<!-- fragmento: despues/src/main/java/com/cleanarchgame/ejemplo/despues/UseCaseConfig.java -->
```java
@Bean
BoletinRepository boletinRepository(JdbcTemplate jdbcTemplate) {
    return new BoletinJdbcRepository(jdbcTemplate);
}
// ...
@Bean
CerrarBoletinUseCase cerrarBoletinUseCase(BoletinRepository boletines, Clock reloj) {
    return new CerrarBoletinUseCase(boletines, reloj);
}
```

Y el premio: el caso de uso entero, probado sin Spring y sin base.

<!-- fragmento: despues/src/test/java/com/cleanarchgame/ejemplo/despues/application/CerrarBoletinUseCaseTest.java -->
```java
private final BoletinesEnMemoria boletines = new BoletinesEnMemoria();
private final CerrarBoletinUseCase cerrarBoletin = new CerrarBoletinUseCase(boletines, RELOJ);
// ...
@Test
void si_el_boletin_no_se_puede_cerrar_no_guarda_nada() {
    boletines.agregar(boletinDeSofia(List.of(nota("7")), List.of()));

    assertThatThrownBy(() -> cerrarBoletin.ejecutar(new Pedido(1, 1))).isInstanceOf(FaltanNotasException.class);
    assertThat(boletines.guardados()).isEmpty();
}
```

## Qué costó

Contado en este mismo ejemplo: el código de `src/main` de cada versión ("líneas de código" son las que no están en
blanco ni son comentarios) y los tiempos que informa surefire en tres corridas en la máquina donde se escribió, sin
el arranque de Maven ni de la JVM. El test de contrato y los datos son compartidos y no entran en la cuenta.

| | `antes/` | `despues/` |
|---|---|---|
| Archivos Java | 8 | 18: 10 de dominio, 3 de aplicación, 3 adapters, el arranque y el armado |
| Líneas | 329 | 485 |
| Líneas de código | 260 | 344 |
| Tests | 14: el contrato | 35: el mismo contrato, 18 unitarios y 3 de arquitectura |
| Tiempo de los tests unitarios | no hay | entre 8 y 12 ms los 18 juntos |
| Tiempo de los tests de arquitectura | no hay | entre 0.31 y 0.32 s los 3 |
| Tiempo del test de contrato | entre 1.100 y 1.111 s | entre 1.049 y 1.057 s |

`despues/` tiene más del doble de archivos y un 47 % más de líneas (un 32 % más de líneas de código). Lo que compra
eso:

- Las reglas se prueban solas: los 18 tests unitarios corren en milisegundos, mientras que el contrato tarda alrededor
  de un segundo, la mitad solo en levantar Spring y H2. Para un bug de redondeo alcanza con
  [`PromedioTest`](despues/src/test/java/com/cleanarchgame/ejemplo/despues/domain/PromedioTest.java).
- El cierre se puede llamar desde un job, una cola o una importación sin fingir un request, y las reglas viajan con
  él.
- Cambiar el JSON toca el DTO del controller; cambiar el esquema toca el adapter; cambiar el framework toca adapters
  y configuración. El dominio no se entera de ninguno de los tres.
- La regla de dependencia no depende de la buena voluntad: `ArquitecturaTest` falla si alguien mete Spring o JDBC en
  el dominio o en el caso de uso.

Y lo que no compra: una funcionalidad de este tamaño, que nadie más llama y que no cambia, se lee de un tirón en
`antes/`, y es más corta. La cuenta se da vuelta cuando la funcionalidad crece, se reusa o hay que cambiarla con miedo.
Los archivos de más tampoco son abstracciones de más: no hay una interfaz para el promedio, ni un framework de mapeo,
ni eventos. La única interfaz es el puerto, porque es la que da vuelta la flecha.

## Dos formas de llevar esto a un monolito real

`antes/` es chico; un monolito real tiene años, cientos de funcionalidades y una escuela que no puede parar. Hay dos
caminos para llevarlo a la forma de `despues/`, y este README no elige: el equipo todavía no decidió, y la decisión es
suya. Los dos se cuentan igual: qué es, cómo sería el primer paso con esta funcionalidad, qué se gana y qué se paga.

### Estrangular

Un sistema nuevo crece al lado del monolito y se queda con sus funcionalidades de a una. Un gateway delante de todo
decide, ruta por ruta, quién atiende; el monolito sigue con todo lo demás hasta que deja de recibir pedidos y se apaga.

**El primer paso con esta funcionalidad.** `despues/` se despliega como un servicio aparte y el gateway le pasa una
sola ruta. El servicio nuevo es el único que escribe los boletines cerrados. Las notas siguen siendo del monolito: el
adapter de `BoletinRepository` se las pide (al principio, a la API del monolito) en lugar de leer sus tablas. Si algo
sale mal, la ruta vuelve al monolito.

```text
POST /boletines/{alumnoId}/cierre   →  servicio nuevo (despues/)
todo lo demás                       →  monolito
```

**Qué se gana.**

- Cada funcionalidad se corta por separado y se revierte apuntando su ruta otra vez al monolito.
- El código nuevo nace sobre un stack actual, sin la versión vieja del framework.
- El cierre viejo se puede apagar y borrar en cuanto nadie lo usa, sin esperar al resto.

**Qué se paga.**

- Un gateway más delante de todo y dos sistemas para operar, cada uno con su deploy y su monitoreo; mientras las
  notas sigan siendo del monolito, el servicio nuevo no cierra nada si la API del monolito no responde.
- Los datos viven en dos lugares por un tiempo: los boletines cerrados le llegan al monolito con demora, por un relay
  que alguien tiene que mantener andando.
- Hay que encontrar cada job, reporte e integración que lee o escribe boletines y apuntarlo al servicio nuevo.

### Refactorizar desde adentro

El mismo sistema, reorganizado en módulos con una API pública, de a uno por vez. Las dependencias entre módulos van
en una sola dirección y el build las hace cumplir; el deploy y la base siguen siendo uno solo.

**El primer paso con esta funcionalidad.** Dentro del monolito nace un módulo `boletines` con los paquetes de
`despues/` y una API pública: `CerrarBoletinUseCase`. El controller viejo queda fino y la llama. Después, cada
llamador que cerraba boletines por su cuenta (el job nocturno, la importación) se muda a esa API, y una regla como la
de `ArquitecturaTest` impide que otro módulo toque las clases internas de `boletines`.

```text
monolito/
  boletines/        API pública: CerrarBoletinUseCase
    domain/  application/  adapters/   (internos)
  inscripciones/    sigue como estaba, por ahora
```

**Qué se gana.**

- Un solo sistema y un solo deploy todo el camino: no suma piezas para operar.
- La regla del cierre se decide en un solo lugar, dentro del módulo `boletines` y detrás de su API pública.
- Los límites los vigila el build: un atajo desde otro módulo hace fallar el build.

**Qué se paga.**

- Hay que mover cada llamador a la API del módulo, y hasta que termina, el orden nuevo casi no se nota desde afuera.
- La actualización del framework sigue siendo de todo el sistema a la vez: `boletines` no puede adelantarse.
- La base compartida puede mantener acoplados a los módulos por sus tablas (un reporte que lee `boletin_materia`
  directo, por ejemplo), y las reglas de límites solo frenan lo que alguien previó.

### Lo que comparten

- Los cinco pasos de arriba son los mismos en los dos caminos. Lo que cambia es dónde termina viviendo `despues/`: en
  un servicio al lado o en un módulo adentro.
- Antes de tocar el código viejo, tests de caracterización: fijan lo que hace hoy, rarezas incluidas, no lo que
  debería hacer. `CierreDeBoletinContractTest` es exactamente eso: se corre contra `antes/`, después contra
  `despues/`, y si los dos pasan, la migración no cambió nada de lo que el test mira (la respuesta y lo que queda en
  la base).
- Se migra de a partes, por capacidad de la escuela (los boletines, no "la capa de persistencia"), y se empieza por
  sus reglas.

## El mismo diseño, a tamaño real

El backend del juego tiene esta forma a tamaño real, en [`backend/`](../backend):

- [`backend/domain`](../backend/domain): `Partida` y `Combate`, entidades que protegen sus reglas.
- [`backend/application`](../backend/application): un caso de uso por clase, con sus puertos en `port`.
- [`backend/adapters`](../backend/adapters): el web, con `UseCaseTransaccional` (la transacción en el borde) y
  `GlobalExceptionHandler`; la persistencia, con su propia entity y su mapper.
- [`backend/bootstrap`](../backend/bootstrap): `UseCaseConfig`, el armado en un solo lugar.

La diferencia: allá las capas son módulos Maven y el build impide que `domain` o `application` vean Spring; acá son
paquetes de un mismo módulo, y lo vigila `ArquitecturaTest`.
