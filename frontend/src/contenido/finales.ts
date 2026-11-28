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
    queEs: 'Un sistema nuevo al lado, que le saca funcionalidades al monolito de a una.',
    queCuesta: 'Dos sistemas para operar hasta que el viejo se apague.',
  },
  REFACTOR_INTERNO: {
    titulo: 'Refactorizar desde adentro',
    queEs: 'El mismo sistema, ordenado en módulos con límites que el build hace cumplir.',
    queCuesta: 'Todo queda en el framework viejo hasta el último día.',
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
    titulo: 'El Monolito, estrangulado',
    texto:
      'Pusiste una ruta en la puerta de entrada y le fuiste sacando funcionalidades al monolito de a una, sin parar la escuela ni un día. Cuando dejó de llegarle el último pedido, lo apagaste y borraste lo viejo. Así termina este camino: con un sistema nuevo andando y uno viejo apagado.',
    seGana: [
      'Cada funcionalidad se corta por separado y se puede revertir: si falla, la ruta vuelve a apuntar al sistema viejo.',
      'El código nuevo nace sobre un stack actual, sin cargar con la versión vieja del framework.',
      'Lo viejo se apaga de verdad: cuando nadie lo usa, se borra.',
    ],
    sePaga: [
      'Una pieza más delante de todo (la ruta en la puerta de entrada) y dos sistemas para operar.',
      'Los datos viven en dos lugares por un tiempo, con demora y un relevo que alguien tiene que mantener andando.',
      'Hay que encontrar cada job, reporte e integración que toca lo que se movió.',
    ],
  },
  REFACTOR_INTERNO: {
    titulo: 'El Monolito, ordenado por dentro',
    texto:
      'Armaste módulos con una API pública y fuiste mudando las dependencias del monolito de a una, sin parar la escuela ni un día. Cuando el build empezó a frenar los atajos, cada regla ya se decidía en un solo lugar. Así termina este camino: con el mismo sistema, ordenado por dentro.',
    seGana: [
      'Un solo sistema y un solo deploy todo el camino: no hay nada más que operar.',
      'Cada regla se decide en un solo lugar, dentro de un módulo con su API pública.',
      'Los límites los vigila el build: un atajo entre módulos hace fallar la compilación.',
    ],
    sePaga: [
      'Semanas de mover llamadores antes de que se note algo desde afuera.',
      'El mismo deploy, la misma base y la versión vieja del framework son de todos hasta el final.',
      'Las reglas de límites las escribe y mantiene alguien, y solo frenan lo que alguien previó.',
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
