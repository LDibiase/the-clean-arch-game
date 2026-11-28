interface Props {
  actual: number
  maxima: number
}

export function BarraDeVida({ actual, maxima }: Props) {
  const porcentaje = maxima > 0 ? Math.max(0, Math.min(100, (actual / maxima) * 100)) : 0
  return (
    <div className="vida">
      <div className="vida__barra" aria-hidden="true">
        <div className="vida__relleno" style={{ width: `${porcentaje}%` }} />
      </div>
      <p className="vida__texto">
        vida {actual} de {maxima}
      </p>
    </div>
  )
}
