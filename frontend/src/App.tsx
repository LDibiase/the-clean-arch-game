import type { ReactNode } from 'react'
import type { VistaPartida } from './api/tipos'
import { ErrorDeConexion } from './componentes/ErrorDeConexion'
import { PantallaTitulo } from './pantallas/PantallaTitulo'
import { usePartida, type EstadoPartida } from './estado/usePartida'

// Sin respuesta del servidor (status 0) o un fallo suyo (5xx): no hay nada que mostrar salvo reintentar.
function esErrorDeConexion(error: EstadoPartida['error']): boolean {
  return error !== null && (error.status === 0 || error.status >= 500)
}

// Provisoria: las tareas siguientes la reemplazan por la sala del calabozo y el combate.
function PartidaProvisoria({ partida, error }: { partida: VistaPartida; error: string | null }) {
  return (
    <main className="pantalla">
      <h1 className="titulo-pantalla">
        Calabozo {partida.calabozo.numero}: {partida.calabozo.nombre}
      </h1>
      <p>Aprendiz: {partida.apodo}</p>
      {error && (
        <p role="alert" className="mensaje-error">
          {error}
        </p>
      )}
    </main>
  )
}

// Único lugar donde se decide qué pantalla se dibuja.
function elegirPantalla({ partida, cargando, listo, error, acciones }: EstadoPartida): ReactNode {
  if (esErrorDeConexion(error)) {
    return <ErrorDeConexion mensaje={error!.mensaje} onReintentar={() => void acciones.reintentar()} />
  }
  if (!listo) {
    return (
      <main className="pantalla">
        <p role="status">Cargando...</p>
      </main>
    )
  }
  if (partida === null) {
    return (
      <PantallaTitulo
        enviando={cargando}
        error={error?.mensaje ?? null}
        onComenzar={(apodo) => void acciones.registrar(apodo)}
      />
    )
  }
  return <PartidaProvisoria partida={partida} error={error?.mensaje ?? null} />
}

export default function App() {
  return elegirPantalla(usePartida())
}
