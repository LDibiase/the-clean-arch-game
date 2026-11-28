import { useEffect, useRef } from 'react'
import type { Efectividad, HechizoLanzado, VistaRonda } from '../api/tipos'
import { Codigo } from './Codigo'

const TITULOS: Record<Efectividad, string> = {
  CRITICO: '¡Golpe crítico!',
  PARCIAL: 'Golpe parcial',
  ERROR: '¡Fallaste!',
}

interface Props {
  ronda: VistaRonda
  /** Lo que el jugador lanzó; la partida de la ronda ya trae la situación siguiente. */
  lanzado: HechizoLanzado | null
  onContinuar: () => void
}

export function ResultadoDeRonda({ ronda, lanzado, onContinuar }: Props) {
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
      {lanzado && <p className="texto-largo">Tu hechizo: {lanzado.hechizo}</p>}
      <p className="texto-largo">{ronda.explicacion}</p>
      {lanzado && (
        <>
          <h3 className="subtitulo">Antes</h3>
          <Codigo fuente={lanzado.codigo} />
        </>
      )}
      {ronda.codigoArreglado !== null && (
        <>
          <h3 className="subtitulo">Así queda</h3>
          <Codigo fuente={ronda.codigoArreglado} />
        </>
      )}
      <button
        type="button"
        className="boton"
        onClick={(evento) => {
          // El segundo clic de un doble clic sobre un hechizo caería acá y taparía el resultado sin leerlo.
          if (evento.detail > 1) return
          onContinuar()
        }}
      >
        Continuar
      </button>
    </section>
  )
}
