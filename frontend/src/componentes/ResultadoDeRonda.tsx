import { useEffect, useRef } from 'react'
import type { Efectividad, VistaRonda } from '../api/tipos'
import { Codigo } from './Codigo'

const TITULOS: Record<Efectividad, string> = {
  CRITICO: '¡Golpe crítico!',
  PARCIAL: 'Golpe parcial',
  ERROR: '¡Fallaste!',
}

interface Props {
  ronda: VistaRonda
  onContinuar: () => void
}

export function ResultadoDeRonda({ ronda, onContinuar }: Props) {
  const titulo = useRef<HTMLHeadingElement>(null)

  // Al aparecer el resultado, el foco pasa a su título: sin esto quedaría en un botón que ya no existe.
  useEffect(() => {
    titulo.current?.focus()
  }, [])

  // El daño es el que aplicó el servidor (`danio`), no el que sugiere la efectividad.
  const consecuencia = ronda.efectividad === 'ERROR' ? 'Perdiste un corazón' : `−${ronda.danio} de vida`

  return (
    <section className={`resultado resultado--${ronda.efectividad.toLowerCase()}`}>
      <h2 ref={titulo} tabIndex={-1} className="resultado__titulo">
        {TITULOS[ronda.efectividad]}
      </h2>
      <p className="resultado__consecuencia">{consecuencia}</p>
      <p className="texto-largo">{ronda.explicacion}</p>
      {ronda.codigoArreglado !== null && (
        <>
          <h3 className="subtitulo">Así queda</h3>
          <Codigo fuente={ronda.codigoArreglado} />
        </>
      )}
      <button type="button" className="boton" onClick={onContinuar}>
        Continuar
      </button>
    </section>
  )
}
