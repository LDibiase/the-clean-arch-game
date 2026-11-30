// Espejo de los records de `backend/application/.../vista`. Los campos null
// del backend se declaran con `| null`.

export type Camino = 'ESTRANGULAR' | 'REFACTOR_INTERNO'

export type Efectividad = 'CRITICO' | 'PARCIAL' | 'ERROR'

export type TipoEnemigo = 'MENOR' | 'BOSS' | 'BOSS_FINAL'

export type EstadoCombate = 'EN_CURSO' | 'ESPERANDO_CAMINO' | 'GANADO' | 'PERDIDO'

export interface VistaEnemigo {
  id: string
  nombre: string
  tipo: TipoEnemigo
  concepto: string
  vencido: boolean
  disponible: boolean
}

export interface VistaCalabozo {
  numero: number
  total: number
  nombre: string
  introduccion: string
  enemigos: VistaEnemigo[]
}

/** Un hechizo antes de lanzarlo: no revela su efectividad ni su explicación. */
export interface VistaHechizo {
  id: string
  nombre: string
}

/** Los hechizos vienen en el orden en que se muestran al jugador. */
export interface VistaSituacion {
  contexto: string
  codigo: string
  hechizos: VistaHechizo[]
}

export interface VistaCombate {
  enemigoId: string
  vidaEnemigo: number
  vidaMaxima: number
  corazones: number
  corazonesMaximos: number
  estado: EstadoCombate
  /**
   * La ronda que se muestra: se devuelve al lanzar, y el servidor rechaza un pedido de otra ronda (repetido, o de un
   * combate anterior). La cuenta es de toda la partida: un combate nuevo sigue desde donde iba, no vuelve a 0.
   */
  ronda: number
  /** null salvo que el combate esté EN_CURSO. */
  situacion: VistaSituacion | null
}

export interface VistaPartida {
  apodo: string
  calabozo: VistaCalabozo
  /** null si no hay un combate abierto. */
  combate: VistaCombate | null
  puedeBajar: boolean
  terminada: boolean
  caminoElegido: Camino | null
  /** Solo viene con la partida terminada (puede ser un string vacío). */
  repoUrl: string | null
}

/** Una opción que el jugador no eligió, con su efectividad y el porqué. */
export interface VistaOpcion {
  nombre: string
  efectividad: Efectividad
  explicacion: string
}

export interface VistaRonda {
  efectividad: Efectividad
  explicacion: string
  /** null cuando la efectividad es ERROR. */
  codigoArreglado: string | null
  danio: number
  /** Las opciones no elegidas, de la mejor a la peor; vacía cuando la efectividad es ERROR. */
  otrasOpciones: VistaOpcion[]
  partida: VistaPartida
}

/** El hechizo lanzado y el código sobre el que se lanzó, para mostrarlos junto al resultado. */
export interface HechizoLanzado {
  hechizo: string
  codigo: string
}

export type Rol = 'JUGADOR' | 'ADMIN'

/** Lo que devuelve el servidor al crear una cuenta o entrar: el token de la sesión y, para un jugador, su partida. */
export interface VistaSesion {
  token: string
  rol: Rol
  /** null para un administrador: no juega. */
  partida: VistaPartida | null
}

/** Cuántos hechizos lanzó el jugador y cómo le fue en cada uno. */
export interface VistaConteo {
  lanzados: number
  criticos: number
  parciales: number
  errores: number
  porcentajeDeCriticos: number
}

/** Las estadísticas propias del jugador: el total, y el desglose por calabozo. */
export interface VistaEstadisticas {
  apodo: string
  calabozoActual: number
  terminada: boolean
  caminoElegido: Camino | null
  total: VistaConteo
  /** Siempre seis elementos: el índice 0 es el calabozo 1. */
  porCalabozo: VistaConteo[]
  combatesPerdidos: number
  /** ISO-8601, o null si no hay rondas registradas. */
  primeraJugada: string | null
  ultimaJugada: string | null
}

/** Una fila de la lista del administrador: cómo va un jugador, sin el desglose. */
export interface VistaJugador {
  id: string
  apodo: string
  calabozoActual: number
  terminada: boolean
  porcentajeDeCriticos: number
  /** ISO-8601, o null si no hay rondas registradas. */
  ultimaJugada: string | null
}

/** Una página de la lista de jugadores del administrador. */
export interface VistaPaginaDeJugadores {
  jugadores: VistaJugador[]
  /** Desde 0. */
  pagina: number
  haySiguiente: boolean
}
