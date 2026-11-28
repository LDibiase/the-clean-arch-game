import { memo, type CSSProperties } from 'react'
import { sprites, type DefinicionSprite } from './definiciones'

interface Props {
  /** Id del enemigo (o `heroe`). Si no tiene sprite se dibuja `desconocido`. */
  id: string
  /**
   * Tamaño en píxeles de pantalla de cada píxel del sprite, para los atributos `width` y `height`.
   * Dentro de un `.retrato` manda el CSS: la escala cambia con el ancho de la pantalla.
   */
  escala?: number
  /** Texto alternativo; sin él, el sprite es decorativo y se oculta a los lectores de pantalla. */
  etiqueta?: string
}

interface Tira {
  x: number
  y: number
  largo: number
  color: string
}

/** Las tiras horizontales de píxeles seguidos del mismo color: se dibuja un rectángulo por tira. */
function tirasDe({ paleta, filas }: DefinicionSprite): Tira[] {
  return filas.flatMap((fila, y) => {
    const tiras: Tira[] = []
    for (let x = 0; x < fila.length; ) {
      const caracter = fila[x]
      let fin = x + 1
      while (fin < fila.length && fila[fin] === caracter) fin++
      if (caracter !== '.' && Object.hasOwn(paleta, caracter)) tiras.push({ x, y, largo: fin - x, color: paleta[caracter] })
      x = fin
    }
    return tiras
  })
}

// `memo`: con las mismas props no se vuelve a dibujar (la sala se redibuja con cada pedido).
export const Sprite = memo(function Sprite({ id, escala = 4, etiqueta }: Props) {
  const idUsado = Object.hasOwn(sprites, id) ? id : 'desconocido'
  const definicion = sprites[idUsado]
  const alto = definicion.filas.length
  const ancho = definicion.filas[0].length

  const accesibilidad = etiqueta === undefined ? { 'aria-hidden': true } : { role: 'img', 'aria-label': etiqueta }
  // El CSS calcula el tamaño con la grilla del sprite: ancho x alto por una escala entera.
  const grilla = { '--ancho': ancho, '--alto': alto } as CSSProperties

  return (
    <svg
      className="sprite"
      data-sprite={idUsado}
      width={ancho * escala}
      height={alto * escala}
      viewBox={`0 0 ${ancho} ${alto}`}
      shapeRendering="crispEdges"
      style={grilla}
      {...accesibilidad}
    >
      {tirasDe(definicion).map(({ x, y, largo, color }) => (
        <rect key={`${x}-${y}`} x={x} y={y} width={largo} height={1} fill={color} />
      ))}
    </svg>
  )
})
