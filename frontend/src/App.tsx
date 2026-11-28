import { useState, type ReactNode } from 'react'
import type { HechizoLanzado, VistaPartida } from './api/tipos'
import { ErrorDeConexion } from './componentes/ErrorDeConexion'
import { PantallaCalabozo } from './pantallas/PantallaCalabozo'
import { PantallaCombate } from './pantallas/PantallaCombate'
import { PantallaElegirCamino } from './pantallas/PantallaElegirCamino'
import { PantallaFinal } from './pantallas/PantallaFinal'
import { PantallaTitulo } from './pantallas/PantallaTitulo'
import { pantallaDe } from './estado/pantallaDe'
import { esPartidaDesactualizada, usePartida, type EstadoPartida } from './estado/usePartida'

// Sin respuesta del servidor (status 0), un fallo suyo (5xx) o una ruta que no existe (404 sin el
// cuerpo de error del servidor, por ejemplo una URL de API mal configurada): no hay nada que
// mostrar salvo reintentar. Un 404 `no_encontrado` en una acción no entra acá: se trata como un
// 409 (aviso en la misma pantalla y recarga), ver `esPartidaDesactualizada`.
function esErrorDeConexion(error: EstadoPartida['error']): boolean {
  if (error === null || esPartidaDesactualizada(error)) return false
  return error.status === 0 || error.status >= 500 || error.status === 404
}

/** Estado que es solo de la interfaz: el servidor no lo conoce. */
interface EstadoDeInterfaz {
  /** Enemigo cuya victoria el jugador ya cerró ("Volver a la sala"): el servidor conserva el combate ganado. */
  victoriaDescartadaDe: string | null
  /** Desde el final, el jugador pidió mirar la última sala. */
  viendoSala: boolean
  lanzado: HechizoLanzado | null
}

interface Interfaz extends EstadoDeInterfaz {
  descartarVictoria: (enemigoId: string | null) => void
  verSala: (viendo: boolean) => void
  recordarLanzado: (lanzado: HechizoLanzado) => void
  /** Empieza un combate y, si el servidor lo aceptó, olvida lo que era del combate anterior. */
  iniciarCombate: (enemigoId: string) => void
}

function pantallaDePartida(partida: VistaPartida, estado: EstadoPartida, ui: Interfaz): ReactNode {
  const { ultimaRonda, cargando, error, acciones } = estado
  const mensajeDeError = error?.mensaje ?? null
  const combate = partida.combate
  const victoriaDescartada = combate !== null && combate.enemigoId === ui.victoriaDescartadaDe

  switch (pantallaDe(partida, ultimaRonda, victoriaDescartada, ui.viendoSala)) {
    case 'combate':
      return (
        <PantallaCombate
          partida={partida}
          combate={combate!}
          ronda={ultimaRonda}
          lanzado={ui.lanzado}
          enviando={cargando}
          error={mensajeDeError}
          onLanzar={(hechizoId) => {
            // La partida que vuelve con la ronda ya trae la situación siguiente: se recuerda la
            // actual, y solo si el pedido sale de verdad (no si hay otro en vuelo).
            const situacion = combate!.situacion
            const hechizo = situacion?.hechizos.find((h) => h.id === hechizoId)
            void acciones.lanzarHechizo(hechizoId, () => {
              if (situacion && hechizo) ui.recordarLanzado({ hechizo: hechizo.nombre, codigo: situacion.codigo })
            })
          }}
          onContinuar={acciones.cerrarRonda}
          onReintentar={ui.iniciarCombate}
          onVolver={() => ui.descartarVictoria(combate!.enemigoId)}
        />
      )
    case 'camino':
      return (
        <PantallaElegirCamino
          partida={partida}
          combate={combate!}
          enviando={cargando}
          error={mensajeDeError}
          onElegir={(camino) => void acciones.elegirCamino(camino)}
        />
      )
    case 'final':
      return (
        <PantallaFinal
          partida={partida}
          enviando={cargando}
          error={mensajeDeError}
          onRevancha={ui.iniciarCombate}
          onVerSala={() => ui.verSala(true)}
        />
      )
    case 'sala':
      return (
        <PantallaCalabozo
          partida={partida}
          enviando={cargando}
          error={mensajeDeError}
          onEnfrentar={ui.iniciarCombate}
          onBajar={() => void acciones.bajar()}
          onVerFinal={partida.terminada ? () => ui.verSala(false) : undefined}
        />
      )
  }
}

// Único lugar donde se decide qué pantalla se dibuja.
function elegirPantalla(estado: EstadoPartida, ui: Interfaz): ReactNode {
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
  return pantallaDePartida(partida, estado, ui)
}

export default function App() {
  const estado = usePartida()
  const [victoriaDescartadaDe, setVictoriaDescartadaDe] = useState<string | null>(null)
  const [viendoSala, setViendoSala] = useState(false)
  const [lanzado, setLanzado] = useState<HechizoLanzado | null>(null)
  const [cargaInicialVista, setCargaInicialVista] = useState(false)

  // Al cargar una partida ya terminada, el combate ganado que el servidor conserva es el del jefe
  // final, y su pantalla de victoria ya se vio en otra visita: se va directo al final.
  if (!cargaInicialVista && estado.listo) {
    setCargaInicialVista(true)
    const combate = estado.partida?.combate
    if (estado.partida?.terminada && combate?.estado === 'GANADO') setVictoriaDescartadaDe(combate.enemigoId)
  }

  const ui: Interfaz = {
    victoriaDescartadaDe,
    viendoSala,
    lanzado,
    descartarVictoria: setVictoriaDescartadaDe,
    verSala: setViendoSala,
    recordarLanzado: setLanzado,
    iniciarCombate: (enemigoId) =>
      void estado.acciones.iniciarCombate(enemigoId).then((aceptado) => {
        // Se olvida solo si empezó un combate nuevo: si falló, la victoria cerrada sigue cerrada.
        // Sin esto, tras la revancha contra el jefe final (mismo id) la segunda victoria saltearía
        // su pantalla de cierre.
        if (!aceptado) return
        setVictoriaDescartadaDe(null)
        setViendoSala(false)
        setLanzado(null)
      }),
  }

  return elegirPantalla(estado, ui)
}
