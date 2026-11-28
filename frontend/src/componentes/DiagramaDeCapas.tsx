import { memo, useId, type CSSProperties } from 'react'
import {
  CAPAS,
  problemaDelCalabozo,
  REGLA_DE_DEPENDENCIA,
  type IdCapa,
  type ProblemaDelCalabozo,
  type Zona,
} from '../contenido/capas'

/*
 * El diagrama se dibuja como los sprites: una grilla de celdas, cada una de una tinta, y un rect por tira de celdas
 * seguidas de la misma tinta. Los anillos se rasterizan con la distancia al centro; el contorno de cada anillo es la
 * fila de celdas que toca al de afuera. Los colores salen del CSS (.capas__tinta--*): el acento es el del calabozo.
 */
const LADO = 45
const CENTRO = 22
/** Unidades del viewBox por celda: con la escala 5 del CSS, el SVG se ve 1:1 y las letras miden 12px. */
const CELDA = 5
/** Borde exterior de cada anillo, del centro hacia afuera, en celdas. */
const RADIOS = [6.5, 11.5, 16.5, 21.5]
const AFUERA = CAPAS.length

type Tinta = IdCapa | 'linea' | 'flecha' | 'acento' | 'raya' | 'punteado' | 'contraflecha'
type Marca = 'rayas' | 'flecha-al-reves' | 'mezcla'

/** El orden en que se dibujan las tintas (no se pisan: cada celda tiene una sola). */
const TINTAS: Tinta[] = ['frameworks', 'adapters', 'casos-de-uso', 'dominio', 'acento', 'raya', 'linea', 'punteado', 'flecha', 'contraflecha']

/**
 * Lo que distingue a la zona resaltada además del color: un anillo rayado, la flecha al revés con la frontera
 * punteada, o todo el dibujo mezclado y con los contornos punteados.
 */
const MARCAS: Record<Zona, Marca> = {
  dominio: 'rayas',
  'casos-de-uso': 'rayas',
  adapters: 'rayas',
  frameworks: 'rayas',
  flecha: 'flecha-al-reves',
  todo: 'mezcla',
}

interface Celda {
  tinta: Tinta
  resaltada: boolean
}

type Grilla = (Celda | null)[][]

function diferenciaAngular(a: number, b: number): number {
  return Math.abs(Math.atan2(Math.sin(a - b), Math.cos(a - b)))
}

// Calabozo 1: el anillo de adapters se infla hacia adentro (desde abajo) y aplasta a los de adentro.
const BULTO = { angulo: Math.PI / 2, ancho: 0.8 }

function bulto(angulo: number): number {
  const delta = diferenciaAngular(angulo, BULTO.angulo)
  return delta < BULTO.ancho ? (1 + Math.cos((Math.PI * delta) / BULTO.ancho)) / 2 : 0
}

// Calabozo 5: el anillo de frameworks chorrea hacia el centro; la gota de abajo llega hasta el dominio.
const GOTAS = [
  { angulo: Math.PI / 2, hasta: 2.5 },
  { angulo: -Math.PI / 4, hasta: 8 },
  { angulo: (3 * Math.PI) / 4, hasta: 9 },
  { angulo: Math.PI / 5, hasta: 12.5 },
]

function enUnaGota(dx: number, dy: number): boolean {
  return GOTAS.some(({ angulo, hasta }) => {
    const largo = dx * Math.cos(angulo) + dy * Math.sin(angulo)
    const costado = Math.abs(-dx * Math.sin(angulo) + dy * Math.cos(angulo))
    return largo > hasta && costado < 0.6 + 0.1 * (largo - hasta)
  })
}

/** El anillo de una celda (0 es el dominio), o AFUERA. */
function anilloDe(x: number, y: number, zona: Zona | null): number {
  const [dx, dy] = [x - CENTRO, y - CENTRO]
  const distancia = Math.hypot(dx, dy)
  const inflado = zona === 'adapters' ? bulto(Math.atan2(dy, dx)) : 0
  const radios = [RADIOS[0] - 3 * inflado, RADIOS[1] - 7.5 * inflado, RADIOS[2], RADIOS[3]]
  const anillo = radios.findIndex((radio) => distancia <= radio)
  if (anillo === -1) return AFUERA
  if (zona === 'frameworks' && enUnaGota(dx, dy)) return CAPAS.length - 1
  return anillo
}

/**
 * Calabozo 6: el dibujo cortado en ocho porciones; en cada una los anillos están en otro orden. La porción del
 * norte, la de las letras, está en orden: lo que ya se separó.
 */
const MEZCLAS = [
  [0, 1, 2, 3],
  [2, 0, 3, 1],
  [3, 2, 0, 1],
  [1, 3, 2, 0],
  [2, 3, 1, 0],
  [0, 3, 1, 2],
  [3, 0, 1, 2],
  [1, 2, 3, 0],
]

function porcionDe(x: number, y: number): number {
  const porcion = (2 * Math.PI) / MEZCLAS.length
  const angulo = Math.atan2(y - CENTRO, x - CENTRO) + Math.PI / 2 + porcion / 2
  return Math.floor((((angulo % (2 * Math.PI)) + 2 * Math.PI) % (2 * Math.PI)) / porcion)
}

/** Guiones de dos celdas a lo largo de un contorno. */
function enGuion(x: number, y: number): boolean {
  const [dx, dy] = [x - CENTRO, y - CENTRO]
  return Math.floor(((Math.atan2(dy, dx) + Math.PI) * Math.hypot(dx, dy)) / 2) % 2 === 0
}

/**
 * Las flechas: una desde el oeste y otra desde el este, cada una cruza los cuatro anillos y apunta al centro. El
 * norte queda para las letras.
 */
const RAYOS = [
  { dx: -1, dy: 0 },
  { dx: 1, dy: 0 },
]
const ESTE = 1
/** La punta toca el dominio; la cola nace en el anillo de afuera. */
const FLECHA = { punta: Math.floor(RADIOS[0]) - 1, cola: RADIOS.at(-1)! - 1.5 }
const LARGO_DE_LA_PUNTA = 4
const FRONTERA_DE_PERSISTENCIA = 1
/** Calabozo 4: la flecha del este sale de casos de uso y su punta queda en persistencia, apuntando hacia afuera. */
const AL_REVES = { cola: Math.ceil(RADIOS[0]) + 1, punta: Math.floor(RADIOS[2]) - 1 }

/** Las celdas de las flechas; en el calabozo 4, la del este es la que está al revés. */
function flechas(zona: Zona | null): Map<string, Tinta> {
  const celdas = new Map<string, Tinta>()
  RAYOS.forEach(({ dx, dy }, rayo) => {
    const poner = (largo: number, costado: number, tinta: Tinta) =>
      celdas.set(`${CENTRO + dx * largo - dy * costado},${CENTRO + dy * largo + dx * costado}`, tinta)
    // `sentido` 1 apunta al centro y -1 hacia afuera.
    const flecha = (cola: number, punta: number, sentido: number, tinta: Tinta) => {
      for (let paso = 0; paso < LARGO_DE_LA_PUNTA; paso++) {
        for (let costado = -paso; costado <= paso; costado++) poner(punta + sentido * paso, costado, tinta)
      }
      const [desde, hasta] = [Math.min(cola, punta), Math.max(cola, punta)]
      for (let largo = desde; largo <= hasta; largo++) poner(largo, 0, tinta)
    }
    if (zona === 'flecha' && rayo === ESTE) flecha(AL_REVES.cola, AL_REVES.punta, -1, 'contraflecha')
    else flecha(FLECHA.cola, FLECHA.punta, 1, 'flecha')
  })
  return celdas
}

/** Las celdas "x,y" pegadas (arriba, abajo o a un costado) a las del núcleo, sin ser del núcleo. */
function contornoDe(nucleo: Set<string>): string[] {
  const contorno = new Set<string>()
  for (const clave of nucleo) {
    const [x, y] = clave.split(',').map(Number)
    for (const vecina of [`${x - 1},${y}`, `${x + 1},${y}`, `${x},${y - 1}`, `${x},${y + 1}`]) {
      if (!nucleo.has(vecina)) contorno.add(vecina)
    }
  }
  return [...contorno]
}

/** Cada letra va sobre una placa de 3 celdas de ancho, en el eje norte de su anillo. */
function placaDe(anillo: number): { filas: number[]; centro: number } {
  if (anillo === 0) return { filas: [CENTRO - 1, CENTRO, CENTRO + 1], centro: CENTRO + 0.5 }
  const [adentro, afuera] = [Math.ceil(RADIOS[anillo - 1]), Math.floor(RADIOS[anillo]) - 1]
  const filas = Array.from({ length: afuera - adentro + 1 }, (_, i) => CENTRO - afuera + i)
  return { filas, centro: CENTRO - (adentro + afuera) / 2 + 0.5 }
}

function rayada(x: number, y: number): Tinta {
  return (x + y) % 3 === 0 ? 'raya' : 'acento'
}

function dibujar(zona: Zona | null): Grilla {
  const anillos = Array.from({ length: LADO }, (_, y) => Array.from({ length: LADO }, (_, x) => anilloDe(x, y, zona)))
  const en = (x: number, y: number) => anillos[y]?.[x] ?? AFUERA
  const vecinos = (x: number, y: number) => [en(x - 1, y), en(x + 1, y), en(x, y - 1), en(x, y + 1)]
  const anilloResaltado = CAPAS.findIndex((capa) => capa.id === zona)
  const punteada = (x: number, y: number): Celda => ({ tinta: enGuion(x, y) ? 'punteado' : 'linea', resaltada: true })
  const [adentro, afuera] = [FRONTERA_DE_PERSISTENCIA, FRONTERA_DE_PERSISTENCIA + 1]

  const grilla: Grilla = anillos.map((fila, y) =>
    fila.map((anillo, x): Celda | null => {
      if (anillo === AFUERA) return null
      const alLado = vecinos(x, y)
      const mezclada = zona === 'todo' && porcionDe(x, y) > 0
      if (Math.max(...alLado) > anillo) {
        // Calabozo 4: la frontera entre casos de uso y persistencia, punteada y de dos celdas de ancho.
        if (mezclada || (zona === 'flecha' && anillo === adentro && alLado.includes(afuera))) return punteada(x, y)
        return { tinta: 'linea', resaltada: false }
      }
      if (zona === 'flecha' && anillo === afuera && alLado.includes(adentro)) return punteada(x, y)
      if (anillo === anilloResaltado) return { tinta: rayada(x, y), resaltada: true }
      if (zona === 'todo') return { tinta: CAPAS[MEZCLAS[porcionDe(x, y)][anillo]].id, resaltada: true }
      return { tinta: CAPAS[anillo].id, resaltada: false }
    }),
  )

  // Las flechas van encima: claras y con contorno, se leen sobre cualquier anillo, sobre las rayas y sobre la mezcla.
  const delDibujo = flechas(zona)
  const alReves = new Set([...delDibujo].filter(([, tinta]) => tinta === 'contraflecha').map(([clave]) => clave))
  const contornoDeLaAlReves = new Set(contornoDe(alReves))
  for (const clave of contornoDe(new Set(delDibujo.keys()))) {
    const [x, y] = clave.split(',').map(Number)
    if (grilla[y]?.[x]) grilla[y][x] = { tinta: 'linea', resaltada: contornoDeLaAlReves.has(clave) }
  }
  for (const [clave, tinta] of delDibujo) {
    const [x, y] = clave.split(',').map(Number)
    grilla[y][x] = { tinta, resaltada: tinta === 'contraflecha' }
  }

  // Las placas de las letras: lisas, para que la letra se lea también sobre las rayas o la mezcla.
  CAPAS.forEach((capa, anillo) => {
    for (const y of placaDe(anillo).filas) {
      for (let x = CENTRO - 1; x <= CENTRO + 1; x++) {
        grilla[y][x] = anillo === anilloResaltado ? { tinta: 'acento', resaltada: true } : { tinta: capa.id, resaltada: false }
      }
    }
  })

  // Calabozo 6: lo resaltado es todo el dibujo.
  if (zona === 'todo') for (const fila of grilla) for (const celda of fila) if (celda) celda.resaltada = true
  return grilla
}

interface Tira {
  x: number
  y: number
  largo: number
}

/** Las tiras de cada tinta, separadas en las de la zona resaltada y las demás. */
function tirasDe(grilla: Grilla): Record<'resaltadas' | 'demas', Map<Tinta, Tira[]>> {
  const tiras = { resaltadas: new Map<Tinta, Tira[]>(), demas: new Map<Tinta, Tira[]>() }
  grilla.forEach((fila, y) => {
    for (let x = 0; x < fila.length; ) {
      const celda = fila[x]
      let fin = x + 1
      while (fin < fila.length && fila[fin]?.tinta === celda?.tinta && fila[fin]?.resaltada === celda?.resaltada) fin++
      if (celda) {
        const grupo = celda.resaltada ? tiras.resaltadas : tiras.demas
        if (!grupo.has(celda.tinta)) grupo.set(celda.tinta, [])
        grupo.get(celda.tinta)!.push({ x, y, largo: fin - x })
      }
      x = fin
    }
  })
  return tiras
}

const dibujos = new Map<Zona | null, ReturnType<typeof tirasDe>>()

/** Cada dibujo se calcula una sola vez: la sala se redibuja con cada pedido. */
function dibujoDe(zona: Zona | null): ReturnType<typeof tirasDe> {
  if (!dibujos.has(zona)) dibujos.set(zona, tirasDe(dibujar(zona)))
  return dibujos.get(zona)!
}

function Tintas({ tiras }: { tiras: Map<Tinta, Tira[]> }) {
  return TINTAS.filter((tinta) => tiras.has(tinta)).map((tinta) => (
    <g key={tinta} className={`capas__tinta--${tinta}`} data-tinta={tinta}>
      {tiras.get(tinta)!.map(({ x, y, largo }) => (
        <rect key={`${x}-${y}`} x={x * CELDA} y={y * CELDA} width={largo * CELDA} height={CELDA} />
      ))}
    </g>
  ))
}

/**
 * Lo que muestra el dibujo, y nada más: lo que anda mal en el calabozo ya está en el texto visible de al lado, y
 * repetirlo acá haría que un lector de pantalla lo lea dos veces.
 */
function descripcionDe(problema: ProblemaDelCalabozo | null): string {
  const anillos = CAPAS.map((capa) => `${capa.nombre} (${capa.detalle})`)
  const regla = REGLA_DE_DEPENDENCIA.toLowerCase()
  const flechas =
    problema?.zona === 'flecha'
      ? `Hay dos flechas: una apunta hacia afuera, desde casos de uso hacia adapters, y la otra hacia el centro. La regla: ${regla}.`
      : `Las flechas cruzan los anillos hacia el centro: ${regla}.`
  const base = `Cuatro anillos, del centro hacia afuera: ${anillos.slice(0, -1).join(', ')} y ${anillos.at(-1)}. ${flechas}`
  return problema ? `${base} Resaltado en este calabozo: ${problema.resaltado}.` : base
}

/** La muestra de un anillo en la leyenda: un cuadrado con su contorno, rayado si es el resaltado. */
function Muestra({ capa, rayas }: { capa: IdCapa; rayas: boolean }) {
  const celdas = [1, 2, 3].flatMap((y) => [1, 2, 3].map((x) => ({ x, y, tinta: rayas ? rayada(x, y) : capa })))
  return (
    <svg className="capas__muestra" viewBox="0 0 5 5" shapeRendering="crispEdges" aria-hidden="true">
      <rect className="capas__tinta--linea" width={5} height={5} />
      {celdas.map(({ x, y, tinta }) => (
        <rect key={`${x}-${y}`} className={`capas__tinta--${tinta}`} x={x} y={y} width={1} height={1} />
      ))}
    </svg>
  )
}

/** Una flecha como las del dibujo, sobre un anillo, apuntando a la derecha: para la regla de dependencia. */
const ICONO = (() => {
  const nucleo = ['1,3', '2,3', '3,3', '4,3', '5,1', '5,2', '5,3', '5,4', '5,5', '6,2', '6,3', '6,4', '7,3']
  const aCeldas = (claves: string[]) => claves.map((clave) => clave.split(',').map(Number))
  return { nucleo: aCeldas(nucleo), contorno: aCeldas(contornoDe(new Set(nucleo))) }
})()

function IconoDeFlecha() {
  return (
    <svg className="capas__icono" viewBox="0 0 9 7" shapeRendering="crispEdges" aria-hidden="true">
      <rect className="capas__tinta--casos-de-uso" width={9} height={7} />
      {(['contorno', 'nucleo'] as const).map((parte) =>
        ICONO[parte].map(([x, y]) => (
          <rect key={`${parte}-${x}-${y}`} className={`capas__tinta--${parte === 'nucleo' ? 'flecha' : 'linea'}`} x={x} y={y} width={1} height={1} />
        )),
      )}
    </svg>
  )
}

interface Props {
  /** El número del calabozo (1 a 6). Con otro número se dibujan las capas sin resaltar nada. */
  calabozo: number
}

export const DiagramaDeCapas = memo(function DiagramaDeCapas({ calabozo }: Props) {
  const id = useId()
  const problema = problemaDelCalabozo(calabozo)
  const zona = problema?.zona ?? null
  const { resaltadas, demas } = dibujoDe(zona)
  const tamanio = { '--lado': LADO } as CSSProperties

  return (
    <figure className="capas">
      <div className="capas__cuadro">
        <svg
          className="capas__svg"
          viewBox={`0 0 ${LADO * CELDA} ${LADO * CELDA}`}
          width={LADO * CELDA}
          height={LADO * CELDA}
          shapeRendering="crispEdges"
          style={tamanio}
          role="img"
          aria-labelledby={`${id}-titulo`}
          aria-describedby={`${id}-descripcion`}
        >
          <title id={`${id}-titulo`}>Diagrama de capas</title>
          <desc id={`${id}-descripcion`}>{descripcionDe(problema)}</desc>
          <Tintas tiras={demas} />
          {zona && (
            <g data-zona={zona} data-marca={MARCAS[zona]}>
              <Tintas tiras={resaltadas} />
            </g>
          )}
          {CAPAS.map((capa, anillo) => (
            <text
              key={capa.id}
              className="capas__letra"
              x={(CENTRO + 0.5) * CELDA}
              y={placaDe(anillo).centro * CELDA}
              textAnchor="middle"
              dominantBaseline="central"
            >
              {capa.letra}
            </text>
          ))}
        </svg>
        {/* La leyenda repite lo que ya dice la descripción del dibujo: se oculta a los lectores de pantalla. */}
        <div className="capas__leyenda" aria-hidden="true">
          <p className="capas__orden">
            Del centro hacia afuera
            {zona === 'todo' && <span className="capas__aca">todo</span>}
          </p>
          <ul className="capas__lista">
            {CAPAS.map((capa) => {
              const marcada = zona === capa.id
              return (
                <li key={capa.id} data-capa={capa.id} className="capas__capa">
                  <Muestra capa={capa.id} rayas={marcada} />
                  <span className="capas__nombre">
                    {capa.nombre}
                    {marcada && <span className="capas__aca">acá</span>}
                  </span>
                  <span className="capas__detalle">{capa.detalle}</span>
                </li>
              )
            })}
          </ul>
        </div>
      </div>
      <figcaption className="capas__pie">
        <p className="capas__regla">
          <IconoDeFlecha />
          <span>
            <span>{REGLA_DE_DEPENDENCIA}</span>
            {zona === 'flecha' && (
              <span className="capas__aca" aria-hidden="true">
                acá
              </span>
            )}
          </span>
        </p>
        {problema && (
          <div className="capas__problema">
            <h2 className="capas__titulo">En este calabozo</h2>
            <p>{problema.texto}</p>
          </div>
        )}
      </figcaption>
    </figure>
  )
})
