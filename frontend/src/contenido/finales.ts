import type { Camino } from '../api/tipos'

// Los dos caminos son una decisión que el equipo todavía no tomó: ningún texto de acá puede
// presentar a uno como mejor. Mismo orden, misma estructura y pesos parecidos en todo.

export interface TarjetaDeCamino {
  titulo: string
  queEs: string
  queCuesta: string
}

/** Las dos tarjetas de la elección de camino, en el orden del contenido del calabozo. */
export const tarjetasDeCamino: Record<Camino, TarjetaDeCamino> = {
  ESTRANGULAR: {
    titulo: 'Estrangular',
    queEs: 'Un sistema nuevo al lado del monolito, que se queda con sus funcionalidades de a una.',
    queCuesta: 'Dos sistemas para operar hasta que el viejo se apague.',
  },
  REFACTOR_INTERNO: {
    titulo: 'Refactorizar desde adentro',
    queEs: 'El mismo sistema, reorganizado en módulos con una API pública, de a uno por vez.',
    queCuesta: 'Todo sigue en el framework viejo y en la misma base hasta terminar.',
  },
}

export interface Final {
  titulo: string
  texto: string
  seGana: string[]
  sePaga: string[]
}

export const finales: Record<Camino, Final> = {
  ESTRANGULAR: {
    titulo: 'Final del camino Estrangular',
    texto:
      'Pusiste un gateway delante de todo y le fuiste pasando funcionalidades al sistema nuevo, de a una, sin parar la escuela ni un día. Cuando el último pedido dejó de llegar al monolito, lo apagaste y borraste su código. Así termina este camino: con un sistema nuevo andando y el viejo apagado.',
    seGana: [
      'Cada funcionalidad se corta por separado y se puede revertir apuntando el gateway al sistema viejo.',
      'El código nuevo nace sobre un stack actual, sin la versión vieja del framework.',
      'Cada pieza vieja se puede apagar en cuanto nadie la usa, sin esperar al resto.',
    ],
    sePaga: [
      'Un gateway más delante de todo y dos sistemas para operar, cada uno con su deploy y su monitoreo.',
      'Los datos viven en dos lugares por un tiempo, con demora y un relay que alguien tiene que mantener andando.',
      'Hay que encontrar cada job, reporte e integración que toca lo que se movió y apuntarlo al sistema nuevo.',
    ],
  },
  REFACTOR_INTERNO: {
    titulo: 'Final del camino Refactorizar desde adentro',
    texto:
      'Armaste módulos con una API pública y fuiste mudando los llamadores del monolito a esa API, de a uno, sin parar la escuela ni un día. Cuando el último llamador la usó, el límite quedó cerrado. Así termina este camino: con un solo sistema, ordenado en módulos.',
    seGana: [
      'Un solo sistema y un solo deploy todo el camino: no suma piezas para operar.',
      'Cada regla se decide en un solo lugar, dentro de un módulo con su API pública.',
      'Los límites los vigila el build: un atajo entre módulos hace fallar la compilación.',
    ],
    sePaga: [
      'Hay que mover cada llamador a la API de su módulo, y hasta que termina el orden nuevo casi no se nota desde afuera.',
      'La actualización del framework sigue siendo de todo el sistema a la vez: ningún módulo puede adelantarse.',
      'La base compartida puede mantener acoplados a los módulos por sus tablas, y las reglas de límites solo frenan lo que alguien previó.',
    ],
  },
}

export interface FilaDelMapa {
  boss: string
  concepto: string
  /** Carpetas o archivos del repositorio, relativos a su raíz. */
  rutas: string[]
  queMirar: string
}

const PORT = 'backend/application/src/main/java/com/cleanarchgame/application/port'
const PERSISTENCE = 'backend/adapters/src/main/java/com/cleanarchgame/adapters/persistence'
const WEB = 'backend/adapters/src/main/java/com/cleanarchgame/adapters/web'

/** Un jefe por fila, en el orden de los calabozos. Los nombres son los del contenido. */
export const mapaDelTesoro: FilaDelMapa[] = [
  {
    boss: 'El Controller Obeso',
    concepto: 'Separar responsabilidades',
    rutas: ['ejemplo-migracion/antes', 'ejemplo-migracion/despues'],
    queMirar: 'La misma funcionalidad antes (un controller gordo) y después, repartida en sus capas.',
  },
  {
    boss: 'El Espectro Anémico',
    concepto: 'Las reglas viven en la entidad',
    rutas: ['backend/domain'],
    queMirar: 'Partida y Combate: entidades que protegen sus propias reglas, sin ningún framework.',
  },
  {
    boss: 'El Service de Mil Cabezas',
    concepto: 'Un caso de uso, una intención',
    rutas: ['backend/application'],
    queMirar: 'Una clase por caso de uso: LanzarHechizoUseCase, IniciarCombateUseCase...',
  },
  {
    boss: 'El Dragón de la Base de Datos',
    concepto: 'Regla de dependencia y puertos',
    rutas: [PORT, PERSISTENCE],
    queMirar: 'El puerto que define el caso de uso y el adapter JPA que lo implementa, con su propia entity y su mapper.',
  },
  {
    boss: 'El Golem del Framework',
    concepto: 'El framework es un detalle',
    rutas: [WEB, 'backend/bootstrap'],
    queMirar: 'Controllers que solo traducen HTTP, la transacción abierta en el borde y el armado en un solo lugar.',
  },
  {
    boss: 'El Monolito',
    concepto: 'Migrar de a partes',
    rutas: ['ejemplo-migracion/README.md'],
    queMirar: 'El paso a paso de antes a después y las dos formas de llevarlo a un monolito real.',
  },
]
