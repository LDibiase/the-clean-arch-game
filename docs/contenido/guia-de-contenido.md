# Guía de contenido

Esta guía es para quien escriba un calabozo (los calabozos 2 a 6 se escriben con
ella). El contenido es lo que enseña: el motor del juego solo reparte daño. La
referencia de tono y de forma es
[`calabozo-1.yaml`](../../backend/adapters/src/main/resources/contenido/calabozo-1.yaml):
leelo entero antes de empezar.

## A quién le hablamos

Ocho desarrolladores Java que conocen Spring MVC y Grails y mantienen un SaaS
legacy de gestión académica para escuelas primarias y secundarias. Nunca usaron
Clean Architecture. Saben de controllers, services, `@Transactional`, JPA,
`LazyInitializationException` y jobs nocturnos; no saben (todavía) qué es un
puerto.

Cada situación es una decisión de diseño sobre código que reconocerían de su
trabajo. Nunca una pregunta de definiciones: si un hechizo se puede acertar
sin mirar el código, la situación está mal planteada.

## Dónde va y cómo se prueba

- Un archivo por calabozo: `backend/adapters/src/main/resources/contenido/calabozo-N.yaml`.
  El juego los carga todos, ordenados por `numero`.
- Probar: `backend/mvnw -f backend/pom.xml -q -pl adapters -am test -Dtest='Calabozo*,Contenido*' -Dsurefire.failIfNoSpecifiedTests=false`
  (antes, `JAVA_HOME` apuntando a un JDK 21 o posterior).
- Si el contenido está roto, la aplicación no arranca y el error nombra el
  archivo. Eso es a propósito.

## Formato

```yaml
numero: 2
nombre: Nombre del calabozo
introduccion: >
  Dos o tres líneas que presentan el concepto y el vocabulario que el
  jugador necesita para decidir.
enemigos:
  - id: c2-gemelos-getter-setter
    nombre: Gemelos Getter y Setter
    tipo: MENOR              # MENOR | BOSS | BOSS_FINAL
    concepto: Una frase con lo que enseña este enemigo
    situaciones:
      - id: c2-gemelos-getter-setter-1
        contexto: >
          Una o dos frases: qué pasó y por qué importa.
        codigo: |
          // el código con el problema
        codigoArreglado: |
          // el código después del hechizo CRITICO
        # camino: ESTRANGULAR  (solo en la fase final de El Monolito)
        hechizos:
          - id: a
            nombre: Una acción, en infinitivo
            efectividad: PARCIAL   # CRITICO | PARCIAL | ERROR
            explicacion: >
              Dos o tres líneas.
```

Detalles de YAML que muerden:

- La prosa (`introduccion`, `contexto`, `explicacion`) va con `>`. Un texto
  suelto (sin `>` ni comillas) que contiene `: ` rompe el YAML.
- En un texto suelto, ` #` (espacio y numeral) empieza un comentario y corta
  el texto **sin avisar**: `nombre: Extraer el paso #2` queda en "Extraer el
  paso". Dentro de `>`, `|` o comillas no pasa.
- El código va con `|`, que respeta saltos de línea e indentación.
- El salto de línea final de `>` y `|` lo saca el adapter: no hace falta `|-`.
- Un texto suelto no puede empezar con `@`, `` ` ``, `"`, `'`, `*`, `&`, `!`,
  `%`, `|`, `>`, `[`, `{` ni `#`, ni con `- `, `? ` o `: `. Si un `nombre`
  necesita empezar así, va entre comillas dobles.
- Una clave desconocida (`camnio`, `explicaion`) o un `numero` que falta hacen
  fallar la carga, con el nombre del archivo en el mensaje.
- Los enemigos se pelean en el orden del archivo: primero los menores, el boss
  al final.

## Ids

- Enemigo: `c<N>-<nombre-en-kebab>`, único en todo el juego. El sprite del
  enemigo se busca por este id, así que no se cambia después.
- Situación: `<idDelEnemigo>-<n>`, con `n` desde 1 y consecutivo en el orden
  del archivo (también en El Monolito, sumando las de cada camino).
- Hechizo: una letra minúscula, única dentro de la situación. La letra del
  CRITICO varía de una situación a otra: el id viaja al navegador y no tiene
  que delatar la respuesta.
- Con el juego desplegado, el texto se cambia libremente, pero no se renombran
  ids ni se reordenan o sacan situaciones. Un combate en curso guarda el id de
  su enemigo, el número de su situación y el orden de sus hechizos: el juego no
  se traba (muestra la situación que quede en ese lugar, o descarta el combate
  si su enemigo ya no existe), pero el jugador ve cambiar la situación en medio
  del combate, o lo empieza de nuevo.

## Idioma y tono

- Español rioplatense neutro, con acentos correctos. Voseo liviano ("vas a
  ver", "cambiaste"). Humor liviano, sin sermón y sin moralejas.
- Los términos técnicos quedan en inglés: controller, service, repository,
  adapter, framework, MVC, job, commit. En la prosa se dice "caso de uso",
  "entidad", "capa", "dominio".
- En el código, negocio en español y sufijos técnicos en inglés: `Alumno`,
  `Boletin`, `inscribir`, `AlumnoController`, `InscripcionRepository`,
  `InscribirAlumnoUseCase`. Los identificadores no llevan acentos; los strings
  y comentarios sí.

## Código

- Máximo **15 líneas y 50 columnas** por bloque (`codigo` y
  `codigoArreglado`), sin tabuladores. Se lee en un celular sin scroll
  horizontal. Indentación de 2 espacios para que entre.
- Estilo Spring MVC o service de Grails, en Java. Dominio escolar: notas,
  boletines, inscripciones, asistencias, cursos, materias, cuotas, trimestres.
- Tiene que parecer código real: nombres creíbles, sin `foo`, sin errores que
  distraigan de la decisión. Un fragmento puede empezar o terminar con un
  comentario `// ...` para ubicarlo dentro de un método más grande.
- `codigoArreglado` muestra la solución del hechizo CRITICO. Se muestra
  después de un CRITICO **y también después de un PARCIAL**, así que tiene
  que leerse bien en los dos casos. Puede mezclar código y comentarios cortos
  que digan dónde vive cada parte.

## Situaciones

- `contexto`: qué pasó y por qué duele, en una o dos frases. Es lo que vuelve
  evaluable la decisión: si el problema es que el job nocturno no puede
  reusar la regla, el contexto lo dice.
- Una situación plantea **una** decisión. El código puede tener más de un
  problema (el código legacy siempre los tiene), pero los hechizos discuten
  uno.
- Cada calabozo enseña su concepto y se apoya en los anteriores. **No se puede
  exigir un concepto de un calabozo posterior** para elegir bien: alguien que
  solo leyó las introducciones y explicaciones previas tiene que poder
  decidir. Sí se puede anunciar la dirección en una explicación ("más abajo
  vas a ver que esta regla puede vivir en el propio Alumno").

## Hechizos

- 3 o 4 por situación, con al menos un CRITICO y al menos un ERROR. Los
  PARCIAL aparecen donde de verdad hay más de una decisión razonable; una
  situación sin PARCIAL está bien.
- Se nombran como acciones, en infinitivo y con lo concreto: "Mover el
  chequeo de deuda adentro del caso de uso", no "Usar Clean Architecture".
- Todos igual de específicos y con largos parecidos. Si el CRITICO es siempre
  el más largo o el único que dice "caso de uso" (o "repository", o
  "entidad"), se adivina sin leer el código. Usá el vocabulario correcto
  también en opciones que son ERROR: "Mover la consulta a un caso de uso con
  su JdbcTemplate" obliga a leer, y de paso enseña por qué es ERROR. Prueba
  rápida: si elegir siempre la opción con la palabra de moda nunca cuesta un
  corazón contra un enemigo, reescribí un distractor.
- Explicaciones de 2 o 3 líneas. El ERROR dice por qué empeora o no resuelve
  (después de un ERROR la misma situación se repite con los hechizos
  reordenados). El PARCIAL dice qué resuelve y qué deja pendiente. El CRITICO
  dice qué gana, sin repetir el nombre del hechizo.

## Doctrina: CRITICO, PARCIAL y ERROR

Se sigue a Robert Martin, sin extremismo. Solo dos cosas son siempre ERROR, y
se leen al pie de la letra:

1. **Saltearse capas**: una pieza de afuera (controller, job, vista,
   validador web) que habla con la base, con un repository o con la API de
   persistencia (`JdbcTemplate`, `EntityManager`, open-in-view) sin pasar por
   la capa de negocio.
2. **Meter un framework donde no va**: en el dominio o en los casos de uso
   (`JdbcTemplate`, `JavaMailSender`, `HttpServletRequest`,
   `ResponseStatusException`, anotaciones de JPA o de Jackson).

Además puede ser ERROR lo **cosmético que no resuelve nada** (pasar el SQL a
una constante, juntar los `if` en un método privado, cambiar `409` por
`HttpStatus.CONFLICT`) y lo que **empeora las cosas**. Esto no sale de una
regla: la explicación tiene que demostrarlo en esa situación. Ejemplos del
calabozo 1:
- sacar el `@Transactional` para que no haya rollback deja cursos cerrados a
  medias;
- copiar una regla en una segunda entrada deja a la tercera sin ella;
- un job que le pega al propio endpoint suma HTTP, login y disponibilidad para
  llamar a un método;
- un caso de uso que devuelve el `Map` del JSON deja al negocio cortado a
  medida de una pantalla;
- esconder un botón no impide nada.

El mismo movimiento puede ser PARCIAL en otra situación. En El Monolito, que el
módulo nuevo llame al endpoint viejo mientras dura la migración es una
transición legítima.

Lo demás es criterio y ahí viven los PARCIAL: **dónde vive una regla o una
validación**, incluido un chequeo extra en el borde (`@Min`/`@Max` en el form)
o en la base (un trigger, una restricción); granularidad (un caso de uso
propio o un método más en un service grande); excepciones o códigos de
resultado; nombres. **Una discusión de nombres o de granularidad nunca es
ERROR.**

Se juzga **el movimiento que propone el hechizo**, no todo lo que queda en el
código. Si el movimiento mismo saltea una capa o mete un framework, es ERROR
aunque arregle algo. Si avanza de verdad pero deja algo que ya estaba mal, puede
ser PARCIAL, y la explicación nombra lo que queda pendiente.

El CRITICO no saltea capas ni mete frameworks en su `codigoArreglado`, y no es
siempre el mismo movimiento: dos situaciones seguidas de un mismo enemigo no
comparten la respuesta crítica (las situaciones se reciclan, así que la última
también va seguida de la primera). El test solo compara los nombres; que no
sea el mismo movimiento con otras palabras lo revisa la lista de abajo.

### Ejemplos resueltos (del calabozo 1)

**"Mover la consulta a un caso de uso (o a un service) con su JdbcTemplate"**:
ERROR por la regla 2, en todos los calabozos. La explicación reconoce primero
la mejora real (el controller deja de hablar con la base) y después dice qué
quedó mal: un framework dentro de la capa de negocio.

**Dónde vive una regla.** En el Duende de las Validaciones, "no se inscribe a
un alumno con deuda" está en el controller y la importación de planillas, que
llama directo al caso de uso, la saltea:

| Hechizo | Efectividad | Por qué |
|---|---|---|
| Copiar el if en un caso de uso nuevo para la importación | ERROR | No saltea capas, pero empeora: dos casos de uso para inscribir, la regla copiada y el original (el que va a usar la próxima entrada) sin revisar la deuda. |
| Agregar un trigger en la base que rechace inscripciones con deuda | PARCIAL | Dónde vive la regla es criterio, y en la base cubre todas las entradas. Pendiente: la regla queda escondida, el error llega como SQL y el `if` del controller sigue. |
| Mover el chequeo de deuda adentro del caso de uso | CRITICO | La regla vive donde pasa la inscripción; el controller solo traduce el rechazo a un 400. |

**Quién arma la respuesta.** En El Controller Obeso, el final del método arma
un `Map` para el JSON y decide de paso quién aprobó:

| Hechizo | Efectividad | Por qué |
|---|---|---|
| Devolver desde el caso de uso el Map listo para el JSON | ERROR | Empeora: el formato de una pantalla se muda al lugar que comparten todos, y el job nocturno recibe fechas como texto. |
| Devolver tal cual el resultado del caso de uso | PARCIAL | Razonable (este juego lo hace): menos código. Pendiente: el JSON queda pegado al resultado del caso de uso. |
| Armar en el controller un DTO a partir del resultado | CRITICO | El caso de uso dice qué pasó; el controller decide cómo se ve. |

## Cantidades

- `MENOR`: al menos 3 situaciones (tiene 4 de vida: 2 rondas perfectas).
- `BOSS`: al menos 6 (10 de vida: 5 rondas perfectas).
- `BOSS_FINAL`: al menos 4 comunes y 3 por cada camino (14 de vida: 8 en la
  fase común y 6 en la del camino elegido).
- Solo el último enemigo de un calabozo es boss, y solo el último calabozo
  puede tener un `BOSS_FINAL` (vencerlo termina el juego).

## Lo que revisan los tests

Al cargar se revisan:
- cantidades y campos obligatorios (incluido `numero`);
- claves desconocidas;
- 3 o 4 hechizos con al menos un CRITICO y un ERROR, e ids de hechizo únicos;
- numeración de calabozos y lugar del `BOSS_FINAL`.

En `ContenidoValidoTest`:
- 15 líneas y 50 columnas;
- explicaciones no vacías;
- ids únicos en todo el juego y con la convención de arriba;
- `codigoArreglado` distinto de `codigo`;
- la letra del CRITICO que varía;
- situaciones seguidas sin el mismo nombre de hechizo CRITICO. Compara solo
  nombres: el mismo movimiento con otras palabras pasa el test;
- que ningún enemigo se venza sin perder un corazón eligiendo siempre el
  nombre más corto, o siempre el más largo. El jugador ve los hechizos
  barajados, así que un empate de largo se resuelve a su favor: entre los
  empatados se juega el mejor (CRITICO, después PARCIAL, después ERROR).

Lo que ningún test ve es si la situación enseña. Para eso está la lista de
abajo.

## Antes de dar por terminada una situación

- [ ] ¿Es una decisión sobre este código, o se responde sin mirarlo?
- [ ] ¿El contexto dice qué duele, de modo que la decisión sea evaluable?
- [ ] ¿Se puede decidir con lo que enseñaron este calabozo y los anteriores?
- [ ] ¿Algún ERROR es en realidad una cuestión de gusto, nombres, granularidad o de dónde vive una regla?
- [ ] ¿Cada ERROR que no sale de las reglas 1 o 2 demuestra en su explicación por qué empeora o no resuelve?
- [ ] ¿Algún PARCIAL saltea capas o mete un framework? Entonces es ERROR.
- [ ] ¿El CRITICO es un movimiento distinto del de la situación anterior y la siguiente, aunque se nombre distinto?
- [ ] ¿El `codigoArreglado` muestra el CRITICO sin saltear capas, deja explícitos los límites de los que depende (dónde empieza y termina una transacción, en qué capa vive cada clase) y se entiende también después de un PARCIAL?
- [ ] ¿Los nombres de hechizo tienen largos parecidos y la letra del CRITICO cambia?
- [ ] ¿El nombre más largo (y el más corto) va rotando entre CRITICO, PARCIAL y ERROR, de modo que elegir por largo cueste un corazón? (`ContenidoValidoTest` lo revisa por enemigo)
- [ ] ¿Elegir siempre la opción con "caso de uso" (o la palabra de moda del calabozo) cuesta algún corazón contra este enemigo?
- [ ] ¿Cada explicación tiene 2 o 3 líneas, sin sermón, y el PARCIAL dice qué deja pendiente?
- [ ] ¿Acentos correctos y términos técnicos en inglés?

## Los seis calabozos

| N | Boss (nombre exacto) | Concepto | Enemigos menores |
|---|---|---|---|
| 1 | El Controller Obeso | Por qué MVC mezcla todo; separar responsabilidades | *Slime de SQL* (acceso a datos en el controller); *Duende de las Validaciones* (regla de negocio en el controller) |
| 2 | El Espectro Anémico | Las reglas viven en la entidad | *Gemelos Getter y Setter* (entidad solo datos, regla afuera); *Zombi Primitivo* (nota como `int`/`String` → value object) |
| 3 | El Service de Mil Cabezas | Un caso de uso, una intención | *Hidra Utils* (`AlumnoService` con decenas de métodos); *Mímico de los Flags* (método con booleanos que hace varias cosas) |
| 4 | El Dragón de la Base de Datos | Regla de dependencia, puertos, inversión | *Murciélago JPA* (anotaciones de persistencia en el dominio); *Araña del new* (caso de uso que instancia el repository concreto) |
| 5 | El Golem del Framework | Web, ORM y framework son detalles | *Fantasma del Request* (`HttpServletRequest`/`ResponseEntity` dentro del caso de uso); *Gárgola de Anotaciones* (`@Transactional`, `@Autowired` en el dominio) |
| 6 | El Monolito | Migrar de a partes | *Heraldo del Big Bang* (reescribir todo de una); *Parásito Compartido* (código nuevo que usa tablas o clases legacy directo, sin puerto) |

El calabozo 1 ya usa estos ids: `c1-slime-sql`, `c1-duende-validaciones` y
`c1-controller-obeso`.

El Monolito (`tipo: BOSS_FINAL`) tiene 4 o más situaciones sin `camino` sobre
principios comunes (de a partes, empezar por el dominio, aislar lo viejo
detrás de un puerto, tests de caracterización antes de tocar); 3 o más con
`camino: ESTRANGULAR` (enrutar una funcionalidad al sistema nuevo, convivencia
de datos, apagar lo viejo); y 3 o más con `camino: REFACTOR_INTERNO` (extraer
un módulo dentro del monolito, cortar dependencias cíclicas, límites entre
paquetes). Ningún camino se presenta como superior.
