export type ClaveDeTema = 'titulo' | 'sala' | 'combate' | 'boss' | 'final'

/** Lo que suena de fondo. Con `calabozo` (1 a 6), cuanto más hondo, más grave y más lento. */
export type Tema = { clave: ClaveDeTema; calabozo?: number }

export type Efecto = 'critico' | 'parcial' | 'error' | 'vencido' | 'calabozoSuperado' | 'derrota'

/** Ondas de pulso (el número es el ancho del pulso, en porcentaje), triangular y ruido. */
export type Timbre = 'pulso50' | 'pulso25' | 'pulso125' | 'triangulo' | 'ruido'

/** Percusión: `x` un chasquido de ruido, `o` un golpe grave que cae de tono. */
export type Golpe = 'x' | 'o'

/** Las voces de una partitura van de la más aguda a la más grave. */
export type Papel = 'melodia' | 'armonia' | 'bajo' | 'percusion'

export interface Voz {
  papel: Papel
  timbre: Timbre
  /** Volumen relativo de la voz, de 0 a 1, antes de la mezcla. */
  volumen: number
  /**
   * Compases separados por `|`. Cada paso es una corchea: `A4` dura un paso, `A4:3` tres, `.` es un silencio
   * (`.:4`, cuatro pasos de silencio). En la percusión, `x` y `o` en lugar de notas.
   */
  notas: string
}

export interface Partitura {
  /** Qué es la pieza y cómo debería sentirse, para quien la toque después. */
  idea: string
  tonalidad: string
  /** La nota en que reposa la pieza: el bajo arranca en ella. */
  tonica: string
  /** Las notas permitidas (sin octava); un test controla que no se cuele otra. */
  escala: string[]
  pulsosPorMinuto: number
  pulsosPorCompas: number
  pasosPorPulso: number
  voces: Voz[]
}
