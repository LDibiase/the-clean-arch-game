import { EFECTOS } from './efectos'
import { compilar, frecuenciaDe, midiDe, type Evento, type TemaCompilado } from './notacion'
import { PARTITURAS } from './partituras'
import type { Efecto, Golpe, Papel, Tema, Timbre } from './tipos'

// El motor de sonido, sobre Web Audio: sin archivos de audio, todo se sintetiza. El audio nunca rompe el
// juego: si Web Audio no existe o el navegador no deja crear el contexto, el motor queda sin sonido
// (`disponible` en false) y ninguna llamada lanza. Si falla una sola nota o un solo efecto, se descarta esa
// y el resto sigue sonando.

/** Volúmenes de la mezcla: bajito por defecto, y la música bien por debajo de los efectos. */
export const MEZCLA = { maestro: 0.6, musica: 0.16, efectos: 0.55 }

/**
 * El programador mira cada `intervaloMs` qué notas caen en los próximos `ventana` segundos y las deja
 * programadas en el reloj del audio, que es exacto (el de JavaScript no lo es). Nunca programa a menos de
 * `margen` del presente.
 */
export const PROGRAMACION = {
  intervaloMs: 50,
  ventana: 0.3,
  margen: 0.03,
  /** Un tema nuevo entra `entrada` segundos después de pedirlo; el anterior se desvanece en `fundido`. */
  entrada: 0.15,
  fundido: 0.35,
  /** Al silenciar o al ocultarse la pestaña, todo se apaga en `apagado` y el contexto se suspende en `suspension`. */
  apagado: 0.12,
  suspension: 0.25,
}

export type FabricaDeContexto = () => AudioContext | null

export interface Motor {
  /** false si no hay Web Audio o el navegador no dejó usarlo: no hay sonido ni botón. */
  readonly disponible: boolean
  /** Cada gesto del jugador (clic, toque, tecla) la llama: recién entonces se crea o se reanuda el contexto. */
  iniciar(): void
  /** Silenciado no se programa nada (ni música ni efectos) y el contexto se suspende. */
  silenciar(silenciado: boolean): void
  /** Con la pestaña oculta se apaga todo; al volver, el tema empieza de nuevo. */
  pausar(pausado: boolean): void
  /** Pedir el tema que ya suena no lo reinicia. */
  tocarTema(tema: Tema): void
  tocarEfecto(efecto: Efecto): void
  /** Cierra el contexto. Un gesto posterior lo vuelve a crear. */
  detener(): void
  /** Avisa cuando cambia `disponible`. Devuelve la función para dejar de escuchar. */
  suscribir(oyente: () => void): () => void
}

/** La fábrica del navegador, o null si no tiene Web Audio. No crea el contexto: eso espera a un gesto. */
export function fabricaDelNavegador(): FabricaDeContexto | null {
  const global = globalThis as typeof globalThis & { webkitAudioContext?: typeof AudioContext }
  const Constructor = global.AudioContext ?? global.webkitAudioContext
  return typeof Constructor === 'function' ? () => new Constructor() : null
}

interface Forma {
  ataque: number
  caida: number
  /** Nivel del sostenido, como fracción del pico. */
  sostenido: number
  liberacion: number
}

const FORMAS: Record<Exclude<Papel, 'percusion'>, Forma> = {
  melodia: { ataque: 0.015, caida: 0.15, sostenido: 0.65, liberacion: 0.09 },
  armonia: { ataque: 0.008, caida: 0.18, sostenido: 0.45, liberacion: 0.07 },
  bajo: { ataque: 0.008, caida: 0.12, sostenido: 0.75, liberacion: 0.06 },
}
const FORMA_DE_EFECTO: Forma = { ataque: 0.006, caida: 0.08, sostenido: 0.7, liberacion: 0.04 }
const FORMA_DE_CHASQUIDO: Forma = { ataque: 0.002, caida: 0.015, sostenido: 0.4, liberacion: 0.03 }
const FORMA_DE_GOLPE: Forma = { ataque: 0.004, caida: 0.05, sostenido: 0.35, liberacion: 0.06 }

/** Qué parte de su duración escrita suena cada nota: un poco menos que toda, para que se articulen. */
const LEGATO: Record<Exclude<Papel, 'percusion'>, number> = { melodia: 0.95, armonia: 0.85, bajo: 0.88 }

/** Vibrato leve y tardío en las notas largas de la melodía. */
const VIBRATO = { hercios: 5.2, centesimos: 12, retardo: 0.25, entrada: 0.2, desde: 0.5 }

/** Cuántos armónicos tienen las ondas de pulso: con pocos, suenan redondas y no ásperas. */
const ARMONICOS = 24

/** Lo que tarda una fuente en parar después de que su envolvente llegó a cero. */
const COLA = 0.02

interface Nota {
  timbre: Exclude<Timbre, 'ruido'>
  frecuencia: number
  /** Si está, la altura se desliza hasta acá. */
  hasta?: number
  inicio: number
  duracion: number
  volumen: number
  forma: Forma
  vibrato: boolean
}

interface Reproduccion {
  tema: Tema
  compilado: TemaCompilado
  bus: GainNode
  /** Cuándo (en el reloj del audio) empieza el paso 0 de la primera vuelta. */
  comienzo: number
  /** El próximo paso a programar, contado desde el comienzo: no vuelve a cero en cada vuelta. */
  siguiente: number
}

/** Lo que suena entre que se activa el sonido y se silencia u oculta: se apaga entero de una vez. */
interface Sesion {
  salida: GainNode
  musica: GainNode
  efectos: GainNode
}

function mismoTema(a: Tema, b: Tema): boolean {
  return a.clave === b.clave && a.calabozo === b.calabozo
}

/** Desconecta cada nodo sin dejar escapar nada: una desconexión repetida o rechazada no importa. */
function desconectarTodos(nodos: AudioNode[]) {
  for (const nodo of nodos) seguro(() => nodo.disconnect())
}

/**
 * Arma una voz (una nota, un golpe) y deja que sus nodos se desconecten cuando su fuente termina de sonar. Si
 * armarla falla, se descartan esa voz y sus nodos, y el motor sigue.
 */
function armarVoz(armar: (nodos: AudioNode[], terminarCon: (fuente: AudioScheduledSourceNode) => void) => void) {
  const nodos: AudioNode[] = []
  const terminarCon = (fuente: AudioScheduledSourceNode) => {
    nodos.push(fuente)
    fuente.onended = () => desconectarTodos(nodos)
  }
  try {
    armar(nodos, terminarCon)
  } catch {
    desconectarTodos(nodos)
  }
}

/** Ejecuta algo del navegador que puede lanzar o devolver una promesa rechazada, sin dejar escapar nada. */
function seguro(accion: () => unknown): void {
  try {
    const resultado = accion() as { catch?: (manejar: () => void) => unknown } | undefined
    if (typeof resultado?.catch === 'function') resultado.catch(() => {})
  } catch {
    // El audio es un adorno: si el navegador se niega, el juego sigue sin él.
  }
}

/**
 * Programa la envolvente de una nota con rampas lineales: sube desde cero (ataque), cae al sostenido, lo
 * mantiene y vuelve a cero (liberación). Ningún cambio es instantáneo, así no hay clics. Devuelve cuándo
 * llega a cero.
 */
function envolvente(param: AudioParam, inicio: number, duracion: number, pico: number, forma: Forma): number {
  const ataque = Math.min(forma.ataque, duracion * 0.25)
  const liberacion = Math.min(forma.liberacion, duracion * 0.4)
  const finAtaque = inicio + ataque
  const inicioLiberacion = inicio + duracion - liberacion
  // En una nota corta, la caída se corta antes de llegar al sostenido.
  const caida = Math.min(forma.caida, inicioLiberacion - finAtaque)
  const nivel = pico - pico * (1 - forma.sostenido) * (forma.caida > 0 ? caida / forma.caida : 1)
  param.setValueAtTime(0, inicio)
  param.linearRampToValueAtTime(pico, finAtaque)
  param.linearRampToValueAtTime(nivel, finAtaque + caida)
  param.linearRampToValueAtTime(nivel, inicioLiberacion)
  param.linearRampToValueAtTime(0, inicio + duracion)
  return inicio + duracion
}

export function crearMotor(fabrica: FabricaDeContexto | null = fabricaDelNavegador()): Motor {
  let disponible = fabrica !== null
  let gesto = false
  let silenciado = false
  let pausado = false
  let activo = false
  let tema: Tema | null = null

  let contexto: AudioContext | null = null
  let maestro: GainNode | null = null
  let ruido: AudioBuffer | null = null
  const ondas = new Map<Timbre, PeriodicWave>()
  let sesion: Sesion | null = null
  let reproduccion: Reproduccion | null = null
  /** Nodos que se desvanecieron y se desconectan cuando ya no suenan. */
  let retirados: { nodo: AudioNode; hasta: number }[] = []
  let temporizador: ReturnType<typeof setInterval> | null = null
  let suspension: ReturnType<typeof setTimeout> | null = null
  const oyentes = new Set<() => void>()

  function avisar() {
    for (const oyente of oyentes) seguro(oyente)
  }

  function detenerTemporizadores() {
    if (temporizador !== null) clearInterval(temporizador)
    if (suspension !== null) clearTimeout(suspension)
    temporizador = null
    suspension = null
  }

  function cerrarContexto() {
    const cerrado = contexto
    contexto = null
    maestro = null
    ruido = null
    ondas.clear()
    if (cerrado !== null) seguro(() => cerrado.close())
  }

  /** Desconecta y olvida todo lo que se estaba desvaneciendo: el contexto se cierra o ya nada suena. */
  function soltarRetirados() {
    desconectarTodos(retirados.map(({ nodo }) => nodo))
    retirados = []
  }

  /** Desconecta y olvida lo que ya se desvaneció del todo. */
  function podarRetirados(ahora: number) {
    retirados = retirados.filter(({ nodo, hasta }) => {
      if (hasta > ahora) return true
      seguro(() => nodo.disconnect())
      return false
    })
  }

  /** Algo falló dentro del motor: se apaga el sonido para siempre en esta visita y se avisa. */
  function apagarPorFalla() {
    disponible = false
    activo = false
    detenerTemporizadores()
    reproduccion = null
    sesion = null
    soltarRetirados()
    cerrarContexto()
    avisar()
  }

  /** Ninguna llamada al motor deja escapar un error al juego. */
  function proteger(accion: () => void) {
    if (!disponible) return
    try {
      accion()
    } catch {
      apagarPorFalla()
    }
  }

  function asegurarContexto(): AudioContext | null {
    if (contexto !== null) return contexto
    let creado: AudioContext | null = null
    try {
      creado = fabrica?.() ?? null
    } catch {
      creado = null
    }
    if (creado === null) {
      disponible = false
      avisar()
      return null
    }
    contexto = creado
    maestro = ganancia(MEZCLA.maestro, creado.destination)
    return creado
  }

  function ganancia(valor: number, destino: AudioNode): GainNode {
    const nodo = contexto!.createGain()
    nodo.gain.value = valor
    nodo.connect(destino)
    return nodo
  }

  function onda(timbre: Timbre): PeriodicWave {
    const guardada = ondas.get(timbre)
    if (guardada) return guardada
    const ancho = timbre === 'pulso25' ? 0.25 : timbre === 'pulso125' ? 0.125 : 0.5
    const real = new Float32Array(ARMONICOS + 1)
    const imag = new Float32Array(ARMONICOS + 1)
    for (let n = 1; n <= ARMONICOS; n++) {
      // Serie de Fourier de un pulso, suavizada (Lanczos): arriba pierde aspereza sin perder el carácter.
      const x = (Math.PI * n) / (ARMONICOS + 1)
      real[n] = ((2 / (n * Math.PI)) * Math.sin(n * Math.PI * ancho) * Math.sin(x)) / x
    }
    const nueva = contexto!.createPeriodicWave(real, imag)
    ondas.set(timbre, nueva)
    return nueva
  }

  function ruidoBlanco(): AudioBuffer {
    if (ruido !== null) return ruido
    const largo = Math.floor(contexto!.sampleRate * 0.5)
    ruido = contexto!.createBuffer(1, largo, contexto!.sampleRate)
    const datos = ruido.getChannelData(0)
    for (let i = 0; i < largo; i++) datos[i] = Math.random() * 2 - 1
    return ruido
  }

  /** Desvanece un nodo hasta cero con una rampa y lo anota para desconectarlo cuando ya no suene. */
  function desvanecer(nodo: GainNode, duracion: number) {
    const ahora = contexto!.currentTime
    nodo.gain.setValueAtTime(nodo.gain.value, ahora)
    nodo.gain.linearRampToValueAtTime(0, ahora + duracion)
    retirados.push({ nodo, hasta: ahora + duracion + 2 })
  }

  function programarNota(nota: Nota, destino: AudioNode) {
    armarVoz((nodos, terminarCon) => {
      const ctx = contexto!
      const amplitud = ctx.createGain()
      nodos.push(amplitud)
      amplitud.gain.value = 0
      amplitud.connect(destino)
      const fin = envolvente(amplitud.gain, nota.inicio, nota.duracion, nota.volumen, nota.forma)
      const oscilador = ctx.createOscillator()
      nodos.push(oscilador)
      if (nota.timbre === 'triangulo') oscilador.type = 'triangle'
      else oscilador.setPeriodicWave(onda(nota.timbre))
      oscilador.frequency.setValueAtTime(nota.frecuencia, nota.inicio)
      if (nota.hasta !== undefined) oscilador.frequency.exponentialRampToValueAtTime(nota.hasta, fin)
      oscilador.connect(amplitud)
      terminarCon(oscilador)
      oscilador.start(nota.inicio)
      oscilador.stop(fin + COLA)
      // En un navegador sin `detune`, la nota suena sin vibrato.
      if (nota.vibrato && oscilador.detune) {
        const lfo = ctx.createOscillator()
        nodos.push(lfo)
        lfo.frequency.value = VIBRATO.hercios
        const profundidad = ctx.createGain()
        nodos.push(profundidad)
        profundidad.gain.value = 0
        profundidad.gain.setValueAtTime(0, nota.inicio + VIBRATO.retardo)
        profundidad.gain.linearRampToValueAtTime(VIBRATO.centesimos, nota.inicio + VIBRATO.retardo + VIBRATO.entrada)
        lfo.connect(profundidad)
        profundidad.connect(oscilador.detune)
        terminarCon(lfo)
        lfo.start(nota.inicio)
        lfo.stop(fin + COLA)
      }
    })
  }

  function programarGolpe(golpe: Golpe, inicio: number, volumen: number, destino: AudioNode) {
    armarVoz((nodos, terminarCon) => {
      const ctx = contexto!
      const amplitud = ctx.createGain()
      nodos.push(amplitud)
      amplitud.gain.value = 0
      amplitud.connect(destino)
      if (golpe === 'x') {
        // Un chasquido: ruido blanco por un filtro pasa altos, muy corto.
        const fin = envolvente(amplitud.gain, inicio, 0.05, volumen * 0.6, FORMA_DE_CHASQUIDO)
        const fuente = ctx.createBufferSource()
        nodos.push(fuente)
        fuente.buffer = ruidoBlanco()
        const filtro = ctx.createBiquadFilter()
        nodos.push(filtro)
        filtro.type = 'highpass'
        filtro.frequency.value = 6000
        fuente.connect(filtro)
        filtro.connect(amplitud)
        terminarCon(fuente)
        fuente.start(inicio, Math.random() * 0.4)
        fuente.stop(fin + COLA)
        return
      }
      // Un golpe: una triangular que cae de tono, como un bombo blando.
      const fin = envolvente(amplitud.gain, inicio, 0.14, volumen, FORMA_DE_GOLPE)
      const oscilador = ctx.createOscillator()
      nodos.push(oscilador)
      oscilador.type = 'triangle'
      oscilador.frequency.setValueAtTime(160, inicio)
      oscilador.frequency.exponentialRampToValueAtTime(55, fin)
      oscilador.connect(amplitud)
      terminarCon(oscilador)
      oscilador.start(inicio)
      oscilador.stop(fin + COLA)
    })
  }

  function programarEvento(evento: Evento, inicio: number, compilado: TemaCompilado, bus: AudioNode) {
    const voz = compilado.voces[evento.voz]
    if (evento.golpe !== null) {
      programarGolpe(evento.golpe, inicio, voz.volumen, bus)
      return
    }
    if (evento.midi === null || voz.papel === 'percusion') return
    const duracion = evento.pasos * compilado.segundosPorPaso * LEGATO[voz.papel]
    programarNota(
      {
        timbre: voz.timbre === 'ruido' ? 'triangulo' : voz.timbre,
        frecuencia: frecuenciaDe(evento.midi),
        inicio,
        duracion,
        volumen: voz.volumen,
        forma: FORMAS[voz.papel],
        vibrato: voz.papel === 'melodia' && duracion >= VIBRATO.desde,
      },
      bus,
    )
  }

  /** Una vuelta del programador: deja programado lo que cae dentro de la ventana. */
  function programar() {
    const ctx = contexto
    if (ctx === null) return
    const ahora = ctx.currentTime
    podarRetirados(ahora)
    const actual = reproduccion
    if (actual === null) return
    const { compilado } = actual
    const tiempoDe = (paso: number) => actual.comienzo + paso * compilado.segundosPorPaso
    const primero = ahora + PROGRAMACION.margen
    // Si el temporizador se atrasó (pestaña congelada, hilo ocupado), lo que ya pasó se saltea: nunca se
    // programa en el pasado ni se recupera de a ráfagas.
    if (tiempoDe(actual.siguiente) < primero) {
      actual.siguiente = Math.ceil((primero - actual.comienzo) / compilado.segundosPorPaso - 1e-9)
    }
    const horizonte = ahora + PROGRAMACION.ventana
    while (tiempoDe(actual.siguiente) < horizonte) {
      const inicio = tiempoDe(actual.siguiente)
      for (const evento of compilado.porPaso[actual.siguiente % compilado.pasosPorVuelta]) {
        programarEvento(evento, inicio, compilado, actual.bus)
      }
      actual.siguiente++
    }
  }

  function empezarTema(nuevo: Tema) {
    const bus = ganancia(1, sesion!.musica)
    reproduccion = {
      tema: nuevo,
      compilado: compilar(PARTITURAS[nuevo.clave], nuevo.calabozo),
      bus,
      comienzo: contexto!.currentTime + PROGRAMACION.entrada,
      siguiente: 0,
    }
    programar()
  }

  function activar() {
    const ctx = asegurarContexto()
    if (ctx === null) return
    if (suspension !== null) clearTimeout(suspension)
    suspension = null
    if (ctx.state !== 'running') seguro(() => ctx.resume())
    const salida = ganancia(1, maestro!)
    sesion = { salida, musica: ganancia(MEZCLA.musica, salida), efectos: ganancia(MEZCLA.efectos, salida) }
    activo = true
    if (tema !== null) empezarTema(tema)
    temporizador = setInterval(() => proteger(programar), PROGRAMACION.intervaloMs)
  }

  function desactivar() {
    activo = false
    detenerTemporizadores()
    reproduccion = null
    if (sesion !== null) desvanecer(sesion.salida, PROGRAMACION.apagado)
    sesion = null
    // Se suspende recién cuando terminó de apagarse: suspender con algo sonando se oiría como un corte.
    suspension = setTimeout(
      () =>
        proteger(() => {
          suspension = null
          const ctx = contexto
          if (ctx !== null) podarRetirados(ctx.currentTime)
          if (!activo && ctx !== null && ctx.state === 'running') seguro(() => ctx.suspend())
        }),
      PROGRAMACION.suspension * 1000,
    )
  }

  /** Suena si hubo un gesto, no está silenciado y la pestaña se ve. */
  function actualizar() {
    const debeSonar = disponible && gesto && !silenciado && !pausado
    if (debeSonar && !activo) activar()
    else if (!debeSonar && activo) desactivar()
  }

  return {
    get disponible() {
      return disponible
    },

    iniciar() {
      proteger(() => {
        gesto = true
        if (!activo) {
          actualizar()
          return
        }
        // Ya suena: si el navegador suspendió el contexto por su cuenta, un gesto lo reanuda.
        const ctx = contexto
        if (ctx !== null && ctx.state !== 'running') seguro(() => ctx.resume())
      })
    },

    silenciar(valor) {
      proteger(() => {
        silenciado = valor
        actualizar()
      })
    },

    pausar(valor) {
      proteger(() => {
        pausado = valor
        actualizar()
      })
    },

    tocarTema(nuevo) {
      proteger(() => {
        if (tema !== null && mismoTema(tema, nuevo)) return
        tema = nuevo
        if (!activo) return
        // El tema anterior se desvanece; lo que ya tenía programado suena debajo del fundido y se apaga.
        if (reproduccion !== null) desvanecer(reproduccion.bus, PROGRAMACION.fundido)
        empezarTema(nuevo)
      })
    },

    tocarEfecto(efecto) {
      proteger(() => {
        if (!activo || contexto === null || sesion === null) return
        const comienzo = contexto.currentTime + PROGRAMACION.margen
        for (const nota of EFECTOS[efecto]) {
          programarNota(
            {
              timbre: nota.timbre,
              frecuencia: frecuenciaDe(midiDe(nota.nota)),
              hasta: nota.hasta === undefined ? undefined : frecuenciaDe(midiDe(nota.hasta)),
              inicio: comienzo + nota.inicio,
              duracion: nota.duracion,
              volumen: nota.volumen,
              forma: FORMA_DE_EFECTO,
              vibrato: false,
            },
            sesion.efectos,
          )
        }
      })
    },

    detener() {
      activo = false
      detenerTemporizadores()
      reproduccion = null
      sesion = null
      soltarRetirados()
      cerrarContexto()
    },

    suscribir(oyente) {
      oyentes.add(oyente)
      return () => {
        oyentes.delete(oyente)
      }
    },
  }
}
