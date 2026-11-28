import { sprites } from './definiciones'

interface Props {
  /** Id del enemigo (o `heroe`). Si no tiene sprite se dibuja `desconocido`. */
  id: string
  /** Tamaño en píxeles de pantalla de cada píxel del sprite. */
  escala?: number
  /** Texto alternativo; sin él, el sprite es decorativo y se oculta a los lectores de pantalla. */
  etiqueta?: string
}

export function Sprite({ id, escala = 4, etiqueta }: Props) {
  const idUsado = Object.hasOwn(sprites, id) ? id : 'desconocido'
  const { paleta, filas } = sprites[idUsado]
  const alto = filas.length
  const ancho = filas[0].length

  const accesibilidad = etiqueta === undefined ? { 'aria-hidden': true } : { role: 'img', 'aria-label': etiqueta }

  return (
    <svg
      className="sprite"
      data-sprite={idUsado}
      width={ancho * escala}
      height={alto * escala}
      viewBox={`0 0 ${ancho} ${alto}`}
      shapeRendering="crispEdges"
      {...accesibilidad}
    >
      {filas.flatMap((fila, y) =>
        Array.from(fila, (caracter, x) =>
          caracter === '.' || !Object.hasOwn(paleta, caracter) ? null : (
            <rect key={`${x}-${y}`} x={x} y={y} width={1} height={1} fill={paleta[caracter]} />
          ),
        ),
      )}
    </svg>
  )
}
