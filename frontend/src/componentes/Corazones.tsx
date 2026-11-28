import { Fragment } from 'react'

interface Props {
  restantes: number
  maximos: number
  /** Se acaba de perder uno (la última ronda fue un error): ese corazón parpadea. */
  recienPerdido?: boolean
}

export function Corazones({ restantes, maximos, recienPerdido = false }: Props) {
  return (
    <p className="corazones">
      <span aria-hidden="true" className="corazones__iconos">
        {Array.from({ length: maximos }, (_, i) => (
          <Fragment key={i}>
            {i > 0 && ' '}
            {/* El primero vacío es el que se perdió en esta ronda. */}
            <span className={recienPerdido && i === restantes ? 'corazon corazon--perdido' : 'corazon'}>
              {i < restantes ? '♥' : '♡'}
            </span>
          </Fragment>
        ))}
      </span>{' '}
      <span>
        Corazones: {restantes} de {maximos}
      </span>
    </p>
  )
}
