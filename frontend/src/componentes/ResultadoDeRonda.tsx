import { useEffect, useRef } from 'react'
import type { Efectividad, HechizoLanzado, VistaRonda } from '../api/tipos'
import { Codigo } from './Codigo'
import { enfocarDesdeArriba } from './desdeArriba'
import { sinDobleClic } from './sinDobleClic'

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
  // La página vuelve al principio, donde el enemigo acusa el golpe.
  useEffect(() => {
    enfocarDesdeArriba(titulo.current)
  }, [])

  // El daño es el que aplicó el servidor (`danio`), no el que sugiere la efectividad.
  const consecuencia = ronda.efectividad === 'ERROR' ? 'Perdiste un corazón' : `−${ronda.danio} de vida`
  const arreglado = ronda.codigoArreglado

  return (
    <section className={`resultado resultado--${ronda.efectividad.toLowerCase()}`}>
      <h2 ref={titulo} tabIndex={-1} className="resultado__titulo">
        {TITULOS[ronda.efectividad]}
      </h2>
      <p className="resultado__consecuencia">{consecuencia}</p>
      {lanzado && <p className="texto-largo">Tu hechizo: {lanzado.hechizo}</p>}
      <p className="texto-largo">{ronda.explicacion}</p>
      {(lanzado || arreglado !== null) && (
        // En escritorio, si están los dos, "Antes" y "Así queda" van lado a lado.
        <div className={lanzado && arreglado !== null ? 'resultado__codigos resultado__codigos--dos' : 'resultado__codigos'}>
          {lanzado && (
            <div className="resultado__bloque">
              <h3 className="subtitulo">Antes</h3>
              <Codigo fuente={lanzado.codigo} />
            </div>
          )}
          {arreglado !== null && (
            <div className="resultado__bloque">
              {/* El código arreglado es siempre la solución del golpe crítico: tras un parcial, lo dice. */}
              <h3 className="subtitulo">{ronda.efectividad === 'PARCIAL' ? 'Así queda con el golpe crítico' : 'Así queda'}</h3>
              <Codigo fuente={arreglado} />
            </div>
          )}
        </div>
      )}
      <button
        type="button"
        className="boton"
        // El segundo clic de un doble clic sobre un hechizo caería acá y taparía el resultado sin leerlo.
        onClick={sinDobleClic(onContinuar)}
      >
        Continuar
      </button>
    </section>
  )
}
