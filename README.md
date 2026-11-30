# The Clean Arch Game

Un juego corto, por turnos y en el navegador, que enseña Clean Architecture a desarrolladores Java que vienen de
Spring MVC o Grails. Bajás seis calabozos, y en cada combate leés un fragmento de código de una escuela (notas,
boletines, inscripciones) y elegís el movimiento de diseño que lo arregla. Se juega en una hora, más o menos, y se puede
cortar y retomar.

Si llegaste a este repositorio es porque terminaste el juego: acá cada concepto que peleaste aparece aplicado en código
de verdad. El juego está construido con la arquitectura que enseña, y esa es la mitad del premio.

## Cómo jugar

Se juega acá: <https://the-clean-arch-game.vercel.app>. Para jugar hay que crear una cuenta, con un apodo y una
contraseña.

Seis calabozos, en orden. Para bajar al siguiente hay que vencer al boss. Cada enemigo te muestra una situación, vos
elegís un hechizo y el hechizo puede ser un golpe crítico (2 de daño), uno parcial (1) o un error (0 de daño y perdés un
corazón). Tenés 5 corazones por combate; si se te acaban, reiniciás ese combate y nada más.

| N | Calabozo | Boss | Concepto |
|---|---|---|---|
| 1 | La Cripta del Controller | El Controller Obeso | Por qué MVC mezcla todo; separar responsabilidades |
| 2 | El Osario de los Setters | El Espectro Anémico | Las reglas viven en la entidad |
| 3 | El Nido de las Mil Cabezas | El Service de Mil Cabezas | Un caso de uso, una intención |
| 4 | La Guarida del Esquema | El Dragón de la Base de Datos | Regla de dependencia: puertos e inversión |
| 5 | La Fragua del Framework | El Golem del Framework | Web, ORM y framework son detalles |
| 6 | La Cámara del Gran Registro | El Monolito | Migrar de a partes |

## Correrlo en tu máquina

Necesitás un JDK 21 o posterior, Node 22 o posterior y Docker. El backend se compila con el Maven wrapper
(`backend/mvnw`), así que no hace falta instalar Maven.

### El camino corto: Docker Compose

Levanta Postgres y el backend:

```bash
docker compose up --build
```

El backend queda en `http://localhost:8080`, atado solo a `127.0.0.1` (la primera vez tarda unos minutos en bajar dependencias y
compilar). Si esos puertos están ocupados, se cambian por variables de entorno:
`BACKEND_PORT=18080 POSTGRES_PORT=15432 docker compose up --build`.

Para entrar como administrador, que busca jugadores, ve sus estadísticas y les pone una contraseña nueva si se la
olvidaron, hacen falta dos variables: `JUEGO_ADMIN_APODO` y `JUEGO_ADMIN_CONTRASENA`. Ponelas en un archivo `.env` al
lado de `docker-compose.yml`, que Docker Compose lee solo y git ignora, y no en la línea de comandos, donde quedan
guardadas en el historial de la terminal:

```dotenv
JUEGO_ADMIN_APODO=jefa
JUEGO_ADMIN_CONTRASENA='<una contraseña larga y aleatoria>'
```

Las comillas simples hacen que Compose tome la contraseña tal cual, aunque tenga un `$`. Después se levanta como
siempre, con `docker compose up --build`.

El apodo del administrador no es un secreto: lo único que protege su entrada es la contraseña, y con ella se entra a
los datos de todos los jugadores. Usá un valor aleatorio de entre 12 y 64 caracteres, como el que genera un gestor de
contraseñas.

Sin las dos variables no hay administrador: el juego anda igual, pero nadie puede ponerle una contraseña nueva a un
jugador que se olvidó la suya. Si falta una, la contraseña no tiene entre 12 y 64 caracteres o el apodo no valdría para
un jugador, tampoco hay administrador, y el backend lo avisa en el log al arrancar. A mano, sin Docker Compose, son las
mismas variables de entorno.

El administrador entra por el mismo formulario que un jugador, con ese apodo y esa contraseña, y ve una pantalla para
buscar jugadores por apodo, mirar sus estadísticas y ponerles una contraseña temporal, que cierra las sesiones que
tuvieran abiertas. Sus propias sesiones se cierran cada vez que el backend arranca: después de cambiar su contraseña,
alcanza con reiniciar para que nadie siga adentro con la vieja.

Después, en otra terminal, el frontend:

```bash
cd frontend
npm ci
npm run dev
```

Se abre en `http://localhost:5173`. Si el backend no está en el puerto 8080, copiá `frontend/.env.example` a
`frontend/.env` y ajustá `VITE_API_URL`. Si cambiaste el puerto del frontend, el backend tiene que permitirlo con
`JUEGO_CORS_ORIGENES`.

### A mano

1. Postgres, con los valores que el backend usa por defecto:

   ```bash
   docker run -d --name juego-pg -e POSTGRES_DB=juego -e POSTGRES_USER=juego -e POSTGRES_PASSWORD=juego \
     -p 127.0.0.1:5432:5432 postgres:17
   ```

2. El backend (Flyway crea las tablas al arrancar):

   ```bash
   cd backend
   ./mvnw -q -pl bootstrap -am package -DskipTests
   java -jar bootstrap/target/bootstrap-0.0.1-SNAPSHOT.jar
   ```

3. El frontend, igual que arriba (`cd frontend`, `npm ci`, `npm run dev`).

### Tests

Cada comando se corre desde la raíz del repositorio. Las duraciones son las medidas en una laptop con las dependencias
ya descargadas; la primera corrida suma lo que tarde en bajarlas.

| Qué | Comando | Cuánto tarda |
|---|---|---|
| Backend completo (compila, tests de las cuatro capas y regla del enforcer) | `backend/mvnw -f backend/pom.xml -q verify` | unos 11 segundos |
| Solo el contenido de los calabozos | ver [Agregar o corregir contenido](#agregar-o-corregir-contenido) | unos 3 segundos |
| Ejemplo de antes y después | `backend/mvnw -f ejemplo-migracion/pom.xml -q verify` | unos 5 segundos |
| Frontend | `npm --prefix frontend test -- --run` | unos 2 segundos |
| Build y lint del frontend | `npm --prefix frontend run build` y `npm --prefix frontend run lint` | menos de 1 segundo cada uno |

Los tests del backend usan Testcontainers: necesitan Docker andando. Y antes de cualquier comando de Maven, `JAVA_HOME`
tiene que apuntar a un JDK 21 o posterior.

## La doctrina del juego

El juego sigue a Robert Martin, pero sin extremismo. Solo dos cosas son siempre un error, y se leen al pie de la letra:

1. **Saltearse capas.** Una pieza de afuera (un controller, un job, una vista) que habla con la base, con un repository o
   con la API de persistencia sin pasar por la capa de negocio.
2. **Meter un framework donde no va.** Ni el dominio ni los casos de uso conocen Spring, JPA, Jackson ni la API de
   servlets.

Por eso mover la consulta con su `JdbcTemplate` del controller a un service o a un caso de uso es un error en todos los
calabozos, aunque el controller quede más limpio: el framework se mudó adentro del negocio.

Además puede ser un error lo cosmético que no resuelve nada (pasar el SQL a una constante, juntar los `if` en un método
privado) y lo que empeora las cosas. Eso no sale de una regla: la explicación de cada situación tiene que demostrarlo.

El resto es criterio y ahí viven los golpes parciales: dónde vive una validación, qué granularidad tiene un caso de
uso, cómo se llaman las cosas, si el error es una excepción o un código de resultado. Las explicaciones lo presentan como
un trade-off, no como un dogma, y una discusión de nombres o de granularidad nunca cuesta un corazón. Los dos caminos de
El Monolito, estrangular o refactorizar desde adentro, se tratan igual: ninguno se presenta como el mejor. La guía
completa está en [`docs/contenido/guia-de-contenido.md`](docs/contenido/guia-de-contenido.md).

## Recorrido por el repo

Cada jefe te dejó un mapa del tesoro: dónde mirar en este repositorio para ver su concepto aplicado.

| Boss | Concepto | Dónde mirar | Qué mirar |
|---|---|---|---|
| El Controller Obeso | Separar responsabilidades | [`ejemplo-migracion/antes`](ejemplo-migracion/antes), [`ejemplo-migracion/despues`](ejemplo-migracion/despues) | La misma funcionalidad antes (un controller gordo) y después, repartida en sus capas. |
| El Espectro Anémico | Las reglas viven en la entidad | [`backend/domain`](backend/domain) | `Partida` y `Combate`: entidades que protegen sus propias reglas, sin ningún framework. |
| El Service de Mil Cabezas | Un caso de uso, una intención | [`backend/application`](backend/application) | Una clase por caso de uso: `LanzarHechizoUseCase`, `IniciarCombateUseCase`... |
| El Dragón de la Base de Datos | Regla de dependencia y puertos | [`.../application/port`](backend/application/src/main/java/com/cleanarchgame/application/port), [`.../adapters/persistence`](backend/adapters/src/main/java/com/cleanarchgame/adapters/persistence) | El puerto que define el caso de uso y el adapter JPA que lo implementa, con su propia entity y su mapper. |
| El Golem del Framework | El framework es un detalle | [`.../adapters/web`](backend/adapters/src/main/java/com/cleanarchgame/adapters/web), [`backend/bootstrap`](backend/bootstrap) | Controllers que solo traducen HTTP, la transacción abierta en el borde y el armado en un solo lugar. |
| El Monolito | Migrar de a partes | [`ejemplo-migracion/README.md`](ejemplo-migracion/README.md) | El paso a paso de antes a después y las dos formas de llevarlo a un monolito real. |

El backend es un proyecto Maven con cuatro módulos, y la regla de dependencia es la dirección de las flechas:
`bootstrap` depende de `adapters`, `adapters` de `application`, y `application` de `domain`. Nunca al revés.

- **[`domain`](backend/domain)** tiene las reglas del juego: `Partida`, `Combate`, `Calabozo`, `Hechizo`. Son Java puro y
  protegen sus invariantes (un combate terminado no acepta hechizos, un error cuesta un corazón). No depende de nada
  fuera del JDK.
- **[`application`](backend/application)** tiene un caso de uso por intención (registrar un jugador, iniciar un combate,
  lanzar un hechizo) y los puertos que esos casos necesitan, como `PartidaRepository`. Conoce el dominio y nada más: no
  sabe qué es HTTP, una transacción ni una base de datos.
- **[`adapters`](backend/adapters)** traduce el mundo exterior a esos puertos y casos de uso: los controllers REST, el
  repository de Postgres con JPA y sus migraciones de Flyway, el lector de los calabozos en YAML y el barajado al azar. Acá viven Spring, Jakarta
  Persistence y Jackson, y ninguno entra a `application` ni a `domain`.
- **[`bootstrap`](backend/bootstrap)** es la aplicación Spring Boot: `application.yml` y
  [`UseCaseConfig`](backend/bootstrap/src/main/java/com/cleanarchgame/bootstrap/UseCaseConfig.java), el único lugar donde
  se hace `new` de los casos de uso con sus dependencias.

El build hace cumplir la regla. En [`backend/pom.xml`](backend/pom.xml), el maven-enforcer-plugin corre en `domain` y
`application` y falla el build con "Banned dependencies" si cualquiera de los dos tiene, directa o transitivamente en
scope `compile`, una dependencia cuyo groupId empiece con `org.springframework`, `jakarta`, `javax`,
`com.fasterxml.jackson`, `tools.jackson` u `org.hibernate`. Eso cubre Spring, Jakarta Persistence, la API de servlets y
la de transacciones, y Jackson 2 y 3. Las dependencias de test (JUnit, AssertJ) no cuentan. Sumar un `import` de Spring
en `domain` ya no compila, y sumar la dependencia para que compile rompe el build.

### Un hechizo de punta a punta

Esto es lo que pasa cuando el navegador manda `POST /api/combates/actual/hechizos` con el cuerpo
`{"ronda": 7, "hechizoId": "a"}` y el token de la sesión en el header `Authorization: Bearer <token>`:

0. Antes de llegar a Spring MVC, el pedido pasa por los filters de
   [`FiltrosHttpConfig`](backend/adapters/src/main/java/com/cleanarchgame/adapters/web/FiltrosHttpConfig.java), en
   orden: headers de seguridad, CORS, el límite de pedidos y el tope de 8 KB del cuerpo. Cualquiera de ellos
   puede cortarlo con un error de la misma forma que los demás.
1. [`CombateController.lanzar`](backend/adapters/src/main/java/com/cleanarchgame/adapters/web/CombateController.java)
   recibe el pedido. Es lo único que sabe de HTTP: no tiene reglas.
2. Averigua de qué jugador es el token con
   [`SesionResolver.jugador`](backend/adapters/src/main/java/com/cleanarchgame/adapters/web/SesionResolver.java),
   que se lo pregunta a otro caso de uso, `ResolverSesionUseCase`, y revisa que el cuerpo traiga `ronda` (la del combate
   que el jugador tenía a la vista) y `hechizoId`.
3. Llama a
   [`UseCaseTransaccional.ejecutar`](backend/adapters/src/main/java/com/cleanarchgame/adapters/web/UseCaseTransaccional.java),
   que abre una única transacción en el borde y ejecuta el caso de uso adentro. El caso de uso no lleva `@Transactional`:
   no sabe que existe una transacción.
4. [`LanzarHechizoUseCase.ejecutar`](backend/application/src/main/java/com/cleanarchgame/application/LanzarHechizoUseCase.java)
   es una clase Java común. [`UseCaseConfig`](backend/bootstrap/src/main/java/com/cleanarchgame/bootstrap/UseCaseConfig.java)
   la arma con sus dependencias.
5. Pide la partida al puerto
   [`PartidaRepository.buscar`](backend/application/src/main/java/com/cleanarchgame/application/port/PartidaRepository.java),
   una interfaz que vive en `application`.
6. Quien responde es
   [`PartidaJpaRepository.buscar`](backend/adapters/src/main/java/com/cleanarchgame/adapters/persistence/PartidaJpaRepository.java),
   que lee la entity de JPA y la convierte en un objeto de dominio con
   [`PartidaMapper.aDominio`](backend/adapters/src/main/java/com/cleanarchgame/adapters/persistence/PartidaMapper.java).
7. Pide el calabozo al otro puerto,
   [`CalabozoRepository.buscar`](backend/application/src/main/java/com/cleanarchgame/application/port/CalabozoRepository.java),
   que se implementa leyendo los YAML de contenido.
8. [`Partida.lanzarHechizo`](backend/domain/src/main/java/com/cleanarchgame/domain/Partida.java) delega en
   [`Combate.lanzar`](backend/domain/src/main/java/com/cleanarchgame/domain/Combate.java), donde viven las reglas: un
   hechizo de otra ronda (un pedido repetido, o el de una pestaña que quedó en un combate anterior) se rechaza, un error
   resta un corazón y, si quedan corazones, baraja los hechizos, un golpe aplica el daño, y al vencer al enemigo la
   partida lo anota. La partida también suma el lanzamiento a su cuenta de rondas, con la que empieza el combate
   siguiente: un combate nuevo no vuelve a 0, así que una ronda vale en un solo combate.
9. El caso de uso guarda con `PartidaRepository.guardar`; `PartidaJpaRepository.guardar` copia el estado de la partida a
   la entity con `PartidaMapper.copiarA`, y el repository de Spring Data la persiste. Después anota la ronda en el
   puerto `RegistroDeRondas`, de donde salen las estadísticas del jugador; las dos escrituras van en la misma
   transacción, así que o quedan las dos o ninguna.
10. Con el resultado arma una `VistaRonda`, que se devuelve al controller.
11. Al salir de `UseCaseTransaccional.ejecutar` se confirma la transacción. Si otro pedido modificó la partida en el
    medio, el conflicto de versión aparece ahí, y
    [`GlobalExceptionHandler`](backend/adapters/src/main/java/com/cleanarchgame/adapters/web/GlobalExceptionHandler.java)
    lo traduce a una respuesta HTTP.
12. El controller devuelve la `VistaRonda` y Spring la serializa a JSON.

Como el caso de uso no conoce Spring, se prueba sin Spring: en
[`UseCasesTest`](backend/application/src/test/java/com/cleanarchgame/application/UseCasesTest.java) (por ejemplo,
`lanzar_hechizo_guarda_y_devuelve_resultado_con_partida_actualizada`) se arma con un repository en memoria
([`fakes`](backend/application/src/test/java/com/cleanarchgame/application/fakes)) y corre en milisegundos, sin contexto
de Spring ni base de datos.

## El ejemplo de antes y después

La carpeta [`ejemplo-migracion`](ejemplo-migracion) tiene una sola funcionalidad de la escuela, cerrar el boletín de un
alumno, escrita dos veces: como suele estar en un monolito Spring MVC y con las capas del juego. Las dos pasan el mismo
test; el [README del ejemplo](ejemplo-migracion/README.md) cuenta el paso a paso.

## Agregar o corregir contenido

El contenido es lo que enseña, y vive en un archivo YAML por calabozo:
[`backend/adapters/src/main/resources/contenido`](backend/adapters/src/main/resources/contenido). El formato, el tono, la
doctrina de qué es crítico, parcial o error, y la lista de cosas a revisar están en la
[guía de contenido](docs/contenido/guia-de-contenido.md). Si el contenido está roto, la aplicación no arranca y el error
nombra el archivo.

Para probar solo el contenido:

```bash
backend/mvnw -f backend/pom.xml -q -pl adapters -am test -Dtest='Calabozo*,Contenido*' -Dsurefire.failIfNoSpecifiedTests=false
```

## Desplegarlo

Esto es una guía; no hay nada que correr desde acá. El backend y la base van en Railway, el frontend en Vercel.
Railway es un servicio pago: antes de empezar, mirá su precio vigente.

**Orden:** backend, después frontend, y al final decirle al backend la URL del frontend.

1. **Backend y Postgres en Railway.** Creá un proyecto, sumale una base Postgres y un servicio desde este repositorio
   con **Root Directory** en `backend/`: Railway detecta [`backend/Dockerfile`](backend/Dockerfile) y lo construye. Las
   variables del servicio:

   | Variable | Qué es |
   |---|---|
   | `SPRING_DATASOURCE_URL` | URL JDBC de la base, con la forma `jdbc:postgresql://HOST:PUERTO/BASE` (no la URL `postgresql://` que muestra Railway). |
   | `SPRING_DATASOURCE_USERNAME` | Usuario de la base. |
   | `SPRING_DATASOURCE_PASSWORD` | Contraseña de la base. |
   | `JUEGO_REPO_URL` | URL de este repositorio: es el link que se revela al terminar el juego. |
   | `JUEGO_CORS_ORIGENES` | Orígenes que pueden llamar a la API, separados por comas; en producción, la URL del frontend, sin barra final. |
   | `JUEGO_LIMITE_HEADER_IP` | `X-Real-IP`: el header en el que el borde de Railway pone la IP real del cliente. Sin esto, todos los pedidos parecen venir del proxy y comparten un mismo límite de pedidos (el backend lo avisa una vez en el log). |
   | `JUEGO_ADMIN_APODO` | Apodo del administrador, que busca jugadores, ve sus estadísticas y les pone una contraseña nueva. Ningún jugador puede registrarlo. No es un secreto. Opcional. |
   | `JUEGO_ADMIN_CONTRASENA` | Contraseña del administrador, aleatoria y de entre 12 y 64 caracteres: es lo único que protege su entrada. Si falta esta o el apodo, no hay administrador y nadie puede reiniciar una contraseña olvidada (y si falta solo una, el backend lo avisa en el log). Sus sesiones se cierran en cada despliegue, porque el backend arranca de nuevo. |
   | `PORT` | Puerto en el que escucha el backend. Railway lo define solo; no hace falta tocarlo. |

   La API limita los pedidos y los intentos de entrar (429 con `Retry-After` pasado el límite) y el tamaño del cuerpo
   (413). Cada límite es un token bucket en memoria que arranca con una ráfaga y se recarga de a poco. Los valores por
   defecto no hace falta tocarlos; se cambian con estas variables, que documenta
   [`application.yml`](backend/bootstrap/src/main/resources/application.yml):

   | Variable | Por defecto | Qué limita |
   |---|---|---|
   | `JUEGO_LIMITE_GENERAL_RAFAGA`, `_RECARGA`, `_PERIODO` | 240, 240, `1m` | Toda la API, por IP: ocho personas jugando a la vez desde la misma oficina no lo tocan. |
   | `JUEGO_LIMITE_REGISTRO_RAFAGA`, `_RECARGA`, `_PERIODO` | 60, 20, `1h` | El registro de jugadores, por IP: una charla de 30 personas en el mismo wifi se registra entera. |
   | `JUEGO_LIMITE_REGISTRO_GLOBAL_RAFAGA`, `_RECARGA`, `_PERIODO` | 300, 300, `1h` | El registro sumando todas las IPs: el techo de filas nuevas por hora. Si se agota, nadie nuevo se registra hasta que recargue; quien ya juega sigue. |
   | `JUEGO_LIMITE_LOGIN_RAFAGA`, `_RECARGA`, `_PERIODO` | 30, 30, `15m` | Los intentos de entrar, buenos o malos, por IP: una charla de 30 personas en el mismo wifi entra de una vez. |
   | `JUEGO_LIMITE_LOGIN_POR_APODO_RAFAGA`, `_RECARGA`, `_PERIODO` | 10, 10, `15m` | Los intentos fallidos de entrar con un mismo apodo, desde cualquier IP. Entrar bien no gasta, y el apodo del administrador no se limita. Agotado, ese apodo no entra ni con la contraseña buena hasta que recargue. |
   | `JUEGO_LIMITE_MAXIMO_DE_IPS` | 10000 | Cuántas IPs recuerda cada límite por IP, y cuántos apodos el límite por apodo. |
   | `JUEGO_LIMITE_HABILITADO` | `true` | `false` apaga todos los límites de pedidos y de intentos. |
   | `JUEGO_PEDIDOS_CUERPO_MAXIMO` | `8KB` | El cuerpo de una petición. |

   El host, el puerto, la base, el usuario y la contraseña salen de las variables del servicio de Postgres: el usuario y
   la contraseña van tal cual, y host, puerto y base se combinan en `SPRING_DATASOURCE_URL` como
   `jdbc:postgresql://HOST:PUERTO/BASE`. Railway deja referenciar variables de otro servicio; la sintaxis exacta hay
   que verificarla en su documentación al momento de desplegar. Generá un dominio público para el servicio y anotá la
   URL.

2. **Frontend en Vercel.** Importá el mismo repositorio como proyecto con **Root Directory** en `frontend/`. Vercel
   reconoce Vite sin configuración: [`frontend/vercel.json`](frontend/vercel.json) solo lo declara, porque la app no
   tiene rutas del lado del cliente y no hace falta nada más. Definí la variable `VITE_API_URL` con la URL del backend
   del paso anterior (sin barra final) antes de construir: Vite la incrusta en el build, así que si la cambiás hay que
   volver a desplegar.

3. **Cerrar el círculo.** Con la URL que te dio Vercel, cargá `JUEGO_CORS_ORIGENES` en el backend y dejá que se
   redespliegue.

Para comprobar que anduvo (reemplazá `API` y `FRONT` por las URLs, y el apodo por uno que no exista):

```bash
curl -i https://API/api/partida
curl -s -X POST https://API/api/jugadores -H 'Content-Type: application/json' -d '{"apodo":"prueba","contrasena":"una-clave-de-prueba"}'
curl -si -X OPTIONS https://API/api/partida -H 'Origin: https://FRONT' -H 'Access-Control-Request-Method: GET' | grep -i access-control-allow-origin
```

La primera tiene que devolver 401 con `sin_sesion` y, entre sus headers, `Strict-Transport-Security` (va
solo cuando el pedido llegó por HTTPS); la segunda, un token y el calabozo 1, y la tercera, el origen del frontend.
Después, jugá una partida desde el celular.

**Limpieza, opcional.** Cada jugador que se registra suma una cuenta y una partida, y nada las borra. Si alguna vez
pesan, esta consulta saca a los jugadores que nadie toca hace 90 días y que siguen en el calabozo 1 sin un combate: su
partida, sus rondas y su cuenta, con sus sesiones. Su apodo queda libre otra vez:

```sql
with viejas as (
  delete from partida
  where actualizada_en < now() - interval '90 days'
    and calabozo_actual = 1
    and combate_enemigo_id is null
  returning jugador_id
), rondas as (
  delete from ronda_jugada where jugador_id in (select jugador_id from viejas)
)
delete from cuenta where jugador_id in (select jugador_id from viejas);
```

## Licencia

El código está bajo la licencia MIT: ver [`LICENSE`](LICENSE). El contenido del juego (las situaciones de los
calabozos, los textos, los sprites y la documentación) está bajo Creative Commons Atribución 4.0: ver
[`LICENSE-CONTENIDO.md`](LICENSE-CONTENIDO.md). En los dos casos podés usarlo, copiarlo y adaptarlo, dando crédito.

La tipografía Press Start 2P es de The Press Start 2P Project Authors, bajo la SIL Open Font License 1.1.
