interface Props {
  /** Qué pantalla falta, para que quien juegue en desarrollo sepa dónde está. */
  nombre: string
  error: string | null
}

// Marcador provisorio: la tarea que implemente la pantalla `nombre` lo reemplaza.
export function PantallaPendiente({ nombre, error }: Props) {
  return (
    <main className="pantalla">
      <h1 className="titulo-pantalla">Pantalla pendiente</h1>
      <p>Todavía no está implementada la pantalla: {nombre}.</p>
      {error && (
        <p role="alert" className="mensaje-error">
          {error}
        </p>
      )}
    </main>
  )
}
