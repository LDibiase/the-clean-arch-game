import { useState, type ReactNode } from 'react'
import type { HechizoLanzado, VistaPartida } from './api/tipos'
import { BotonDeSonido } from './componentes/BotonDeSonido'
import { ErrorDeConexion } from './componentes/ErrorDeConexion'
import { PantallaCalabozo } from './pantallas/PantallaCalabozo'
import { PantallaCombate } from './pantallas/PantallaCombate'
import { PantallaElegirCamino } from './pantallas/PantallaElegirCamino'
import { PantallaFinal } from './pantallas/PantallaFinal'
import { PantallaTitulo } from './pantallas/PantallaTitulo'
import { leerToken } from './estado/sesion'
import { pantallaDe, type Pantalla } from './estado/pantallaDe'
import { esPartidaDesactualizada, mensajeParaElJugador, usePartida, type EstadoPartida } from './estado/usePartida'
import type { Tema } from './sonido/tipos'
import { temaDePantalla, useSonidoDeLaPartida } from './sonido/useSonidoDeLaPartida'

// Sin respuesta del servidor (status 0), un fallo suyo (5xx) o una ruta que no existe (404 sin el
// cuerpo de error del servidor, por ejemplo una URL de API mal configurada): no hay nada que
// mostrar salvo reintentar. Un 404 `no_encontrado` en una acción no entra acá: se trata como un
// 409 (aviso en la misma pantalla y recarga), ver `esPartidaDesactualizada`.
//
// Solo con una sesión abierta: sin token, un pedido fallido es el de crear la cuenta o entrar, y el error se muestra en
// el formulario (que conserva lo escrito) en vez de reemplazarlo.
function esErrorDeConexion(error: EstadoPartida['error']): boolean {
  if (error === null || esPartidaDesactualizada(error) || leerToken() === null) return false
  return error.status === 0 || error.status >= 500 || error.status === 404
}

interface Interfaz {
  /** Enemigo cuya pantalla de fin (victoria, o derrota de una revancha) el jugador ya cerró. */
  finCerradoDe: string | null
  /** Desde el final, el jugador pidió mirar la última sala. */
  viendoSala: boolean
  lanzado: HechizoLanzado | null
  cerrarFin: (enemigoId: string) => void
  verSala: (viendo: boolean) => void
  recordarLanzado: (lanzado: HechizoLanzado) => void
  /** Empieza un combate y, si el servidor lo aceptó, olvida lo que era del combate anterior. */
  iniciarCombate: (enemigoId: string) => void
}

function elegidaPara(partida: VistaPartida, estado: EstadoPartida, ui: Interfaz): Pantalla {
  const finCerrado = partida.combate !== null && partida.combate.enemigoId === ui.finCerradoDe
  return pantallaDe(partida, estado.ultimaRonda, finCerrado, ui.viendoSala)
}

function pantallaDePartida(partida: VistaPartida, estado: EstadoPartida, ui: Interfaz): ReactNode {
  const { ultimaRonda, cargando, error, acciones } = estado
  const mensajeDeError = error ? mensajeParaElJugador(error) : null
  const elegida = elegidaPara(partida, estado, ui)

  switch (elegida.pantalla) {
    case 'combate': {
      const combate = elegida.combate
      return (
        <PantallaCombate
          partida={partida}
          combate={combate}
          ronda={ultimaRonda}
          lanzado={ui.lanzado}
          enviando={cargando}
          error={mensajeDeError}
          onLanzar={(hechizoId) => {
            // La partida que vuelve con la ronda ya trae la situación siguiente: se recuerda la
            // actual, y solo si el pedido sale de verdad (no si hay otro en vuelo). Se manda la ronda
            // que el jugador está viendo: si otra pestaña ya la jugó, el servidor responde 409.
            const situacion = combate.situacion
            const hechizo = situacion?.hechizos.find((h) => h.id === hechizoId)
            void acciones.lanzarHechizo(combate.ronda, hechizoId, () => {
              if (situacion && hechizo) ui.recordarLanzado({ hechizo: hechizo.nombre, codigo: situacion.codigo })
            })
          }}
          onContinuar={acciones.cerrarRonda}
          onReintentar={ui.iniciarCombate}
          onVolver={() => ui.cerrarFin(combate.enemigoId)}
          onBajar={() => void acciones.bajar()}
        />
      )
    }
    case 'camino':
      return (
        <PantallaElegirCamino
          partida={partida}
          combate={elegida.combate}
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
          onSesionTerminada={acciones.sesionTerminada}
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
          onCerrarSesion={() => void acciones.cerrarSesion()}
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
        mensaje={mensajeParaElJugador(error!)}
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
  if (estado.rol === 'ADMIN') {
    // La pantalla de administración es de otra tarea: por ahora solo permite salir.
    return (
      <main className="pantalla">
        <h1 className="titulo-pantalla">Administración</h1>
        <button type="button" className="boton boton--secundario" disabled={cargando} onClick={() => void acciones.cerrarSesion()}>
          Cerrar sesión
        </button>
      </main>
    )
  }
  if (partida === null) {
    return (
      <PantallaTitulo
        enviando={cargando}
        error={error ? mensajeParaElJugador(error) : null}
        aviso={estado.aviso}
        onCrear={(apodo, contrasena) => void acciones.registrar(apodo, contrasena)}
        onEntrar={(apodo, contrasena) => void acciones.entrar(apodo, contrasena)}
      />
    )
  }
  return pantallaDePartida(partida, estado, ui)
}

// La música sigue a la pantalla que se elige arriba. Mientras carga, o ante un error de conexión, sigue la que
// sonaba (undefined).
function temaDe(estado: EstadoPartida, ui: Interfaz): Tema | undefined {
  if (esErrorDeConexion(estado.error) || !estado.listo) return undefined
  if (estado.partida === null) return { clave: 'titulo' }
  return temaDePantalla(estado.partida, elegidaPara(estado.partida, estado, ui))
}

export default function App() {
  const estado = usePartida()
  // undefined: el jugador todavía no cerró ningún fin de combate en esta visita.
  const [cerradoPorElJugador, setCerradoPorElJugador] = useState<string | null | undefined>(undefined)
  const [viendoSala, setViendoSala] = useState(false)
  const [lanzado, setLanzado] = useState<HechizoLanzado | null>(null)

  // Lo que el jugador cerró o miró es de su cuenta: al salir, o al entrar otra, se empieza de cero.
  const apodoActual = estado.partida?.apodo ?? null
  const [apodoVisto, setApodoVisto] = useState(apodoActual)
  if (apodoVisto !== apodoActual) {
    setApodoVisto(apodoActual)
    setCerradoPorElJugador(undefined)
    setViendoSala(false)
    setLanzado(null)
  }

  // Si la partida se cargó ya terminada, el combate ganado que el servidor conserva es el del jefe
  // final y su victoria ya se vio en otra visita: se va directo al final. Cuenta la última carga
  // exitosa, no un intento fallido; cualquier cierre o combate nuevo del jugador la reemplaza.
  const alCargar = estado.partidaAlCargar
  const victoriaYaVista =
    alCargar?.terminada && alCargar.combate?.estado === 'GANADO' ? alCargar.combate.enemigoId : null
  const finCerradoDe = cerradoPorElJugador === undefined ? victoriaYaVista : cerradoPorElJugador

  const ui: Interfaz = {
    finCerradoDe,
    viendoSala,
    lanzado,
    cerrarFin: setCerradoPorElJugador,
    verSala: setViendoSala,
    recordarLanzado: setLanzado,
    iniciarCombate: (enemigoId) =>
      void estado.acciones.iniciarCombate(enemigoId).then((aceptado) => {
        // Se olvida solo si empezó un combate nuevo: si falló, el fin cerrado sigue cerrado. Sin esto,
        // tras la revancha contra el jefe final (mismo id) la segunda victoria saltearía su cierre.
        if (!aceptado) return
        setCerradoPorElJugador(null)
        setViendoSala(false)
        setLanzado(null)
      }),
  }

  useSonidoDeLaPartida(temaDe(estado, ui), estado.ultimaRonda, estado.partida)

  return (
    <>
      {elegirPantalla(estado, ui)}
      <BotonDeSonido />
    </>
  )
}
