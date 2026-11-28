import { useSonido } from '../sonido/useSonido'

/**
 * Un parlante de píxeles (grilla de 12x12): con ondas si suena, tachado si está silenciado. Cambia la forma,
 * no solo el color.
 */
function Parlante({ silenciado }: { silenciado: boolean }) {
  return (
    <svg viewBox="0 0 12 12" aria-hidden="true" focusable="false" shapeRendering="crispEdges" fill="currentColor">
      <rect x="1" y="4" width="2" height="4" />
      <rect x="3" y="3" width="1" height="6" />
      <rect x="4" y="2" width="1" height="8" />
      <rect x="5" y="1" width="1" height="10" />
      {silenciado ? (
        <g data-icono="tachado">
          <rect x="7" y="4" width="1" height="1" />
          <rect x="10" y="4" width="1" height="1" />
          <rect x="8" y="5" width="2" height="2" />
          <rect x="7" y="7" width="1" height="1" />
          <rect x="10" y="7" width="1" height="1" />
        </g>
      ) : (
        <g data-icono="ondas">
          <rect x="7" y="5" width="1" height="2" />
          <rect x="9" y="3" width="1" height="1" />
          <rect x="10" y="4" width="1" height="4" />
          <rect x="9" y="8" width="1" height="1" />
        </g>
      )}
    </svg>
  )
}

/**
 * El botón para silenciar o activar el sonido, fijo en una esquina en todas las pantallas. Su nombre dice lo
 * que hace y `aria-pressed` dice si el sonido está silenciado. Sin Web Audio no se dibuja.
 */
export function BotonDeSonido() {
  const { disponible, silenciado, alternar } = useSonido()
  if (!disponible) return null
  return (
    <button type="button" className="boton-sonido" aria-pressed={silenciado} onClick={alternar} data-boton-sonido="">
      <Parlante silenciado={silenciado} />
      <span className="solo-lectores">{silenciado ? 'Activar el sonido' : 'Silenciar el sonido'}</span>
    </button>
  )
}
