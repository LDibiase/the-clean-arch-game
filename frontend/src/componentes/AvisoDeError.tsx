import { useEffect, useRef } from 'react'

interface Props {
  mensaje: string
}

/**
 * El error de la última acción, anunciado como alerta. Si al aparecer queda fuera de la vista (el
 * jugador había bajado hasta los botones), se lo trae a la vista sin mover el foco ni volver al
 * principio de la pantalla.
 */
export function AvisoDeError({ mensaje }: Props) {
  const aviso = useRef<HTMLParagraphElement>(null)
  useEffect(() => {
    const elemento = aviso.current
    if (elemento === null) return
    const { top, bottom } = elemento.getBoundingClientRect()
    if (top < 0 || bottom > window.innerHeight) elemento.scrollIntoView({ block: 'nearest' })
  }, [mensaje])

  return (
    <p ref={aviso} role="alert" className="mensaje-error">
      {mensaje}
    </p>
  )
}
