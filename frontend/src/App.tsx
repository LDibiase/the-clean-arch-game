import { useState, type ReactNode } from 'react'
import type { VistaCombate, VistaPartida, VistaRonda } from './api/tipos'
import { ErrorDeConexion } from './componentes/ErrorDeConexion'
import { PantallaPendiente } from './componentes/PantallaPendiente'
import { PantallaCalabozo } from './pantallas/PantallaCalabozo'
import { PantallaCombate, type HechizoLanzado } from './pantallas/PantallaCombate'
import { PantallaTitulo } from './pantallas/PantallaTitulo'
import { usePartida, type EstadoPartida } from './estado/usePartida'

// Sin respuesta del servidor (status 0), un fallo suyo (5xx) o una ruta que no existe (404, por
// ejemplo una URL de API mal configurada): no hay nada que mostrar salvo reintentar.
function esErrorDeConexion(error: EstadoPartida['error']): boolean {
  return error !== null && (error.status === 0 || error.status >= 500 || error.status === 404)
}

/**
 * Elige la pantalla de una partida ya registrada. Una rama por estado:
 * - ronda pendiente de cerrar: el combate (muestra el resultado, aunque ya haya terminado)
 * - partida terminada / combate ESPERANDO_CAMINO: pendientes de implementar
 * - combate EN_CURSO o PERDIDO, o GANADO sin descartar: el combate
 * - cualquier otro caso: la sala del calabozo
 */
function pantallaDePartida(
  partida: VistaPartida,
  { ultimaRonda, cargando, error, acciones }: EstadoPartida,
  victoriaDescartada: boolean,
  descartarVictoria: () => void,
  lanzado: HechizoLanzado | null,
  recordarLanzado: (lanzado: HechizoLanzado) => void,
): ReactNode {
  const mensajeDeError = error?.mensaje ?? null
  const combate = partida.combate

  const pantallaCombate = (c: VistaCombate, ronda: VistaRonda | null) => (
    <PantallaCombate
      partida={partida}
      combate={c}
      ronda={ronda}
      lanzado={lanzado}
      enviando={cargando}
      error={mensajeDeError}
      onLanzar={(hechizoId) => {
        // La partida que vuelve con la ronda ya trae la situación siguiente: se recuerda la actual.
        const situacion = c.situacion
        const hechizo = situacion?.hechizos.find((h) => h.id === hechizoId)
        if (situacion && hechizo) recordarLanzado({ hechizo: hechizo.nombre, codigo: situacion.codigo })
        void acciones.lanzarHechizo(hechizoId)
      }}
      onContinuar={acciones.cerrarRonda}
      onReintentar={(enemigoId) => void acciones.iniciarCombate(enemigoId)}
      onVolver={descartarVictoria}
    />
  )

  if (combate !== null && ultimaRonda !== null) {
    return pantallaCombate(combate, ultimaRonda)
  }
  if (partida.terminada) {
    return <PantallaPendiente nombre="fin del juego" error={mensajeDeError} />
  }
  if (combate?.estado === 'ESPERANDO_CAMINO') {
    return <PantallaPendiente nombre="elección de camino" error={mensajeDeError} />
  }
  if (combate !== null && !(combate.estado === 'GANADO' && victoriaDescartada)) {
    return pantallaCombate(combate, null)
  }
  return (
    <PantallaCalabozo
      partida={partida}
      enviando={cargando}
      error={mensajeDeError}
      onEnfrentar={(enemigoId) => void acciones.iniciarCombate(enemigoId)}
      onBajar={() => void acciones.bajar()}
    />
  )
}

// Único lugar donde se decide qué pantalla se dibuja.
function elegirPantalla(
  estado: EstadoPartida,
  victoriaDescartada: boolean,
  descartarVictoria: () => void,
  lanzado: HechizoLanzado | null,
  recordarLanzado: (lanzado: HechizoLanzado) => void,
): ReactNode {
  const { partida, cargando, listo, error, acciones } = estado
  if (esErrorDeConexion(error)) {
    return (
      <ErrorDeConexion
        mensaje={error!.mensaje}
        sinConexion={error!.status === 0}
        onReintentar={() => void acciones.reintentar()}
      />
    )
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
  return pantallaDePartida(partida, estado, victoriaDescartada, descartarVictoria, lanzado, recordarLanzado)
}

export default function App() {
  const estado = usePartida()
  // "Volver a la sala" tras ganar es solo estado de la interfaz: el servidor conserva el combate
  // terminado hasta que empieza otro. Se recuerda a qué enemigo corresponde la victoria descartada.
  const [victoriaDescartadaDe, setVictoriaDescartadaDe] = useState<string | null>(null)
  const [lanzado, setLanzado] = useState<HechizoLanzado | null>(null)
  const combate = estado.partida?.combate ?? null
  const victoriaDescartada = combate !== null && combate.enemigoId === victoriaDescartadaDe

  return elegirPantalla(
    estado,
    victoriaDescartada,
    () => setVictoriaDescartadaDe(combate?.enemigoId ?? null),
    lanzado,
    setLanzado,
  )
}
