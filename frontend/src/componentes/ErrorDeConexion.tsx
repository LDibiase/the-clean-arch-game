interface Props {
  mensaje: string
  onReintentar: () => void
  deshabilitado?: boolean
}

export function ErrorDeConexion({ mensaje, onReintentar, deshabilitado = false }: Props) {
  return (
    <main className="pantalla">
      <h1 className="titulo-pantalla">Sin conexión</h1>
      <p role="alert" className="mensaje-error">
        {mensaje}
      </p>
      <button type="button" className="boton" onClick={onReintentar} disabled={deshabilitado}>
        Reintentar
      </button>
    </main>
  )
}
