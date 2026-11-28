interface Props {
  restantes: number
  maximos: number
}

export function Corazones({ restantes, maximos }: Props) {
  return (
    <p className="corazones">
      <span aria-hidden="true" className="corazones__iconos">
        {Array.from({ length: maximos }, (_, i) => (i < restantes ? '♥' : '♡')).join(' ')}
      </span>{' '}
      <span>
        Corazones: {restantes} de {maximos}
      </span>
    </p>
  )
}
