import { useMostrarElPrincipio } from './desdeArriba'

interface Props {
  mensaje: string
  /** true si no hubo respuesta del servidor; false si respondió con un fallo propio (5xx). */
  sinConexion: boolean
  onReintentar: () => void
}

export function ErrorDeConexion({ mensaje, sinConexion, onReintentar }: Props) {
  const pantalla = useMostrarElPrincipio<HTMLElement>()
  return (
    <main ref={pantalla} className="pantalla">
      <h1 className="titulo-pantalla">{sinConexion ? 'Sin conexión' : 'Algo salió mal'}</h1>
      <p role="alert" className="mensaje-error">
        {mensaje}
      </p>
      <button type="button" className="boton" onClick={onReintentar}>
        Reintentar
      </button>
    </main>
  )
}
