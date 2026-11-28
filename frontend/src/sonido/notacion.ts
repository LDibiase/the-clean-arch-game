import type { Golpe, Partitura, Voz } from './tipos'

const CLASES: Record<string, number> = { C: 0, D: 2, E: 4, F: 5, G: 7, A: 9, B: 11 }
const NOTA = /^([A-G])(#|b)?(\d)?$/

/** Semitonos desde el C de su octava (puede ser -1 o 12 para Cb o B#) y la octava, si la tiene. */
function partes(nombre: string): { semitono: number; octava: number | null } {
  const encontradas = NOTA.exec(nombre)
  if (!encontradas) throw new Error(`Nota mal escrita: ${nombre}`)
  const [, letra, alteracion, octava] = encontradas
  const ajuste = alteracion === '#' ? 1 : alteracion === 'b' ? -1 : 0
  return { semitono: CLASES[letra] + ajuste, octava: octava === undefined ? null : Number(octava) }
}

/** La clase de una nota sin octava (`C` = 0 … `B` = 11). */
export function claseDe(nombre: string): number {
  return (partes(nombre).semitono + 12) % 12
}

/** El número MIDI de una nota como `A4`, `F#3` o `Bb2` (A4 = 69 = 440 Hz). */
export function midiDe(nombre: string): number {
  const { semitono, octava } = partes(nombre)
  if (octava === null) throw new Error(`Nota sin octava: ${nombre}`)
  return 12 * (octava + 1) + semitono
}

export function frecuenciaDe(midi: number): number {
  return 440 * 2 ** ((midi - 69) / 12)
}

export interface NotaLeida {
  /** Paso en que empieza, contado desde el principio de la voz. */
  paso: number
  pasos: number
  /** null en la percusión. */
  midi: number | null
  golpe: Golpe | null
}

const FICHA = /^([^:]+)(?::(\d+))?$/

/**
 * Lee una voz escrita en la notación de `Voz.notas`. Devuelve las notas (sin los silencios) y cuántos pasos
 * suma cada compás, para controlar que todos midan lo que marca el compás (lo hace un test). Una ficha mal
 * escrita es un error: así se nota al cargar y no se convierte en un silencio.
 */
export function leerVoz(texto: string): { notas: NotaLeida[]; compases: number[] } {
  const notas: NotaLeida[] = []
  const compases: number[] = []
  let paso = 0
  for (const compas of texto.split('|')) {
    const fichas = compas.trim().split(/\s+/).filter(Boolean)
    if (fichas.length === 0) continue
    let suma = 0
    for (const ficha of fichas) {
      const encontrada = FICHA.exec(ficha)
      const pasos = encontrada?.[2] === undefined ? 1 : Number(encontrada[2])
      if (!encontrada || pasos < 1) throw new Error(`Ficha mal escrita: ${ficha}`)
      const simbolo = encontrada[1]
      if (simbolo === 'x' || simbolo === 'o') notas.push({ paso, pasos, midi: null, golpe: simbolo })
      else if (simbolo !== '.') notas.push({ paso, pasos, midi: midiDe(simbolo), golpe: null })
      paso += pasos
      suma += pasos
    }
    compases.push(suma)
  }
  return { notas, compases }
}

/** Cuanto más hondo el calabozo, más grave y más lento: un semitono menos y un 4 % más lento por nivel. */
export function ajusteDeCalabozo(calabozo?: number): { semitonos: number; tempo: number } {
  if (calabozo === undefined) return { semitonos: 0, tempo: 1 }
  const nivel = Math.min(Math.max(Math.round(calabozo), 1), 6) - 1
  return { semitonos: -nivel, tempo: 1 - 0.04 * nivel }
}

export interface Evento {
  voz: number
  paso: number
  pasos: number
  midi: number | null
  golpe: Golpe | null
}

export interface TemaCompilado {
  voces: Voz[]
  pasosPorVuelta: number
  segundosPorPaso: number
  /** Todos los eventos de una vuelta, en el orden de las voces y luego del tiempo. */
  eventos: Evento[]
  /** Los eventos que empiezan en cada paso de la vuelta. */
  porPaso: Evento[][]
}

/** Una partitura lista para tocar, ya llevada al tono y al tempo del calabozo. */
export function compilar(partitura: Partitura, calabozo?: number): TemaCompilado {
  const { semitonos, tempo } = ajusteDeCalabozo(calabozo)
  const eventos: Evento[] = []
  let pasosPorVuelta = 0
  partitura.voces.forEach((voz, indice) => {
    const { notas, compases } = leerVoz(voz.notas)
    pasosPorVuelta = Math.max(pasosPorVuelta, compases.reduce((a, b) => a + b, 0))
    for (const nota of notas) {
      eventos.push({ voz: indice, paso: nota.paso, pasos: nota.pasos, midi: nota.midi === null ? null : nota.midi + semitonos, golpe: nota.golpe })
    }
  })
  const porPaso: Evento[][] = Array.from({ length: pasosPorVuelta }, () => [])
  for (const evento of eventos) porPaso[evento.paso].push(evento)
  const segundosPorPaso = 60 / (partitura.pulsosPorMinuto * tempo) / partitura.pasosPorPulso
  return { voces: partitura.voces, pasosPorVuelta, segundosPorPaso, eventos, porPaso }
}
