// Un AudioContext de mentira para los tests: jsdom no trae Web Audio. Anota los nodos que se crean, a
// qué se conectan, cuándo arranca y para cada fuente y cada cambio programado de un AudioParam; el
// tiempo (`currentTime`) solo avanza cuando el test lo pide.

export interface EventoDeParam {
  tipo: 'fijar' | 'lineal' | 'exponencial' | 'cancelar' | 'objetivo'
  valor: number
  tiempo: number
}

export class ParamFalso {
  value: number
  readonly eventos: EventoDeParam[] = []

  constructor(valor: number) {
    this.value = valor
  }

  setValueAtTime(valor: number, tiempo: number) {
    this.eventos.push({ tipo: 'fijar', valor, tiempo })
    return this
  }

  linearRampToValueAtTime(valor: number, tiempo: number) {
    this.eventos.push({ tipo: 'lineal', valor, tiempo })
    return this
  }

  exponentialRampToValueAtTime(valor: number, tiempo: number) {
    this.eventos.push({ tipo: 'exponencial', valor, tiempo })
    return this
  }

  setTargetAtTime(valor: number, tiempo: number) {
    this.eventos.push({ tipo: 'objetivo', valor, tiempo })
    return this
  }

  cancelScheduledValues(tiempo: number) {
    this.eventos.push({ tipo: 'cancelar', valor: Number.NaN, tiempo })
    return this
  }
}

export class NodoFalso {
  readonly salidas: (NodoFalso | ParamFalso)[] = []
  desconectado = false

  connect<T extends NodoFalso | ParamFalso>(destino: T): T {
    this.salidas.push(destino)
    return destino
  }

  disconnect() {
    this.desconectado = true
  }
}

export class GananciaFalsa extends NodoFalso {
  readonly gain = new ParamFalso(1)
}

export class FiltroFalso extends NodoFalso {
  type = 'lowpass'
  readonly frequency = new ParamFalso(350)
  readonly Q = new ParamFalso(1)
}

export class FuenteFalsa extends NodoFalso {
  inicio: number | null = null
  fin: number | null = null
  onended: (() => void) | null = null

  start(tiempo = 0) {
    if (this.inicio !== null) throw new Error('start llamado dos veces')
    this.inicio = tiempo
  }

  stop(tiempo = 0) {
    if (this.fin !== null) throw new Error('stop llamado dos veces')
    this.fin = tiempo
  }

  /** La fuente terminó de sonar: el navegador avisa con `onended`. */
  terminar() {
    this.onended?.()
  }
}

export class OsciladorFalso extends FuenteFalsa {
  type = 'sine'
  onda: unknown = null
  readonly frequency = new ParamFalso(440)
  readonly detune = new ParamFalso(0)

  setPeriodicWave(onda: unknown) {
    this.onda = onda
    this.type = 'custom'
  }
}

export class FuenteDeBufferFalsa extends FuenteFalsa {
  buffer: unknown = null
  readonly playbackRate = new ParamFalso(1)
}

export class ContextoFalso {
  currentTime = 0
  state: 'running' | 'suspended' | 'closed'
  readonly sampleRate = 48000
  readonly destination = new NodoFalso()
  readonly fuentes: FuenteFalsa[] = []
  readonly ganancias: GananciaFalsa[] = []
  readonly filtros: FiltroFalso[] = []
  /** resume, suspend y close, en el orden en que se llamaron. */
  readonly llamadas: string[] = []
  /** El `currentTime` de cada suspend. */
  readonly suspensiones: number[] = []

  /** `suspended` imita a un navegador que deja el contexto recién creado sin correr hasta un `resume`. */
  constructor(estado: 'running' | 'suspended' = 'running') {
    this.state = estado
  }

  createOscillator() {
    const oscilador = new OsciladorFalso()
    this.fuentes.push(oscilador)
    return oscilador
  }

  createBufferSource() {
    const fuente = new FuenteDeBufferFalsa()
    this.fuentes.push(fuente)
    return fuente
  }

  createGain() {
    const ganancia = new GananciaFalsa()
    this.ganancias.push(ganancia)
    return ganancia
  }

  createBiquadFilter() {
    const filtro = new FiltroFalso()
    this.filtros.push(filtro)
    return filtro
  }

  createBuffer(canales: number, largo: number, frecuencia: number) {
    const datos = new Float32Array(largo)
    return { numberOfChannels: canales, length: largo, sampleRate: frecuencia, getChannelData: () => datos }
  }

  createPeriodicWave(real: Float32Array, imag: Float32Array) {
    return { real, imag }
  }

  resume() {
    this.llamadas.push('resume')
    this.state = 'running'
    return Promise.resolve()
  }

  suspend() {
    this.llamadas.push('suspend')
    this.suspensiones.push(this.currentTime)
    this.state = 'suspended'
    return Promise.resolve()
  }

  close() {
    this.llamadas.push('close')
    this.state = 'closed'
    return Promise.resolve()
  }

  avanzar(segundos: number) {
    this.currentTime += segundos
  }

  /** Para pasarlo donde se espera un AudioContext de verdad. */
  comoAudioContext(): AudioContext {
    return this as unknown as AudioContext
  }
}

/** La ganancia que va directo a la salida del contexto (el volumen maestro), si ya se creó. */
export function maestroDe(contexto: ContextoFalso): GananciaFalsa | undefined {
  return contexto.ganancias.find((ganancia) => ganancia.salidas.includes(contexto.destination))
}

/** Una nota que se programó: la fuente, su ganancia (la envolvente) y el bus al que va. */
export interface NotaProgramada {
  fuente: FuenteFalsa
  ganancia: GananciaFalsa
  bus: NodoFalso
  inicio: number
  fin: number
  /** La frecuencia con que arranca (null para el ruido). */
  frecuencia: number | null
}

/**
 * Las notas que suenan, en el orden en que se crearon. Una fuente cuya ganancia modula un parámetro (el
 * vibrato) no es una nota.
 */
export function notasDe(contexto: ContextoFalso): NotaProgramada[] {
  const notas: NotaProgramada[] = []
  for (const fuente of contexto.fuentes) {
    let nodo: NodoFalso | ParamFalso | undefined = fuente.salidas[0]
    while (nodo instanceof FiltroFalso) nodo = nodo.salidas[0]
    if (!(nodo instanceof GananciaFalsa)) continue
    const destino = nodo.salidas[0]
    if (!(destino instanceof NodoFalso)) continue
    const frecuencia =
      fuente instanceof OsciladorFalso ? (fuente.frequency.eventos[0]?.valor ?? fuente.frequency.value) : null
    notas.push({ fuente, ganancia: nodo, bus: destino, inicio: fuente.inicio ?? Number.NaN, fin: fuente.fin ?? Number.NaN, frecuencia })
  }
  return notas
}

const EPSILON = 1e-9

/**
 * Los saltos de un parámetro: un valor fijado distinto del que tenía, o una rampa que no tarda nada.
 * Cualquiera de los dos se oye como un clic. `cancelar` y `objetivo` también se informan: el motor no los
 * usa, y con ellos este control dejaría de ser exacto.
 */
export function saltosDe(param: ParamFalso, valorInicial: number): string[] {
  const saltos: string[] = []
  let valor = valorInicial
  let tiempo = Number.NEGATIVE_INFINITY
  for (const evento of param.eventos) {
    if (evento.tipo === 'cancelar' || evento.tipo === 'objetivo') {
      saltos.push(`${evento.tipo} en ${evento.tiempo}`)
      continue
    }
    if (evento.tiempo < tiempo - EPSILON) saltos.push(`evento fuera de orden en ${evento.tiempo}`)
    const cambia = Math.abs(evento.valor - valor) > EPSILON
    if (evento.tipo === 'fijar' && cambia) saltos.push(`salto de ${valor} a ${evento.valor} en ${evento.tiempo}`)
    if (evento.tipo !== 'fijar' && cambia && Math.abs(evento.tiempo - tiempo) <= EPSILON) {
      saltos.push(`rampa instantánea de ${valor} a ${evento.valor} en ${evento.tiempo}`)
    }
    valor = evento.valor
    tiempo = evento.tiempo
  }
  return saltos
}

/** El valor en que queda un parámetro después de su último evento. */
export function valorFinal(param: ParamFalso, valorInicial: number): number {
  return param.eventos.at(-1)?.valor ?? valorInicial
}

/** Una fábrica de contextos que devuelve siempre el mismo contexto falso y cuenta las llamadas. */
export function fabricaFalsa(contexto = new ContextoFalso()) {
  const fabrica = Object.assign(
    () => {
      fabrica.llamadas++
      return contexto.comoAudioContext()
    },
    { llamadas: 0, contexto },
  )
  return fabrica
}
