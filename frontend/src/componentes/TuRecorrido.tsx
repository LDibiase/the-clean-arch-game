import { useEffect, useRef, useState } from 'react'
import { verEstadisticas, ErrorDeApi } from '../api/cliente'
import type { VistaEstadisticas } from '../api/tipos'
import { ResumenDeRecorrido } from './ResumenDeRecorrido'

interface Props {
  /** El servidor ya no reconoce la sesión: se sigue el camino general (volver al título con el aviso). */
  onSesionTerminada: () => void
}

type Estado = { tipo: 'cargando' } | { tipo: 'fallo' } | { tipo: 'listo'; estadisticas: VistaEstadisticas }

/** La sección "Tu recorrido" de la pantalla final: pide las estadísticas al montarse y, si fallan, no estorba. */
export function TuRecorrido({ onSesionTerminada }: Props) {
  const [estado, setEstado] = useState<Estado>({ tipo: 'cargando' })

  // Un solo pedido por montaje: `onSesionTerminada` cambia de identidad en cada render y no debe repetirlo.
  const alTerminarLaSesion = useRef(onSesionTerminada)
  useEffect(() => {
    alTerminarLaSesion.current = onSesionTerminada
  })

  useEffect(() => {
    let vigente = true
    verEstadisticas().then(
      (estadisticas) => {
        if (vigente) setEstado({ tipo: 'listo', estadisticas })
      },
      (e: unknown) => {
        if (!vigente) return
        if (e instanceof ErrorDeApi && e.status === 401 && e.codigo === 'sin_sesion') {
          alTerminarLaSesion.current()
        } else {
          setEstado({ tipo: 'fallo' })
        }
      },
    )
    return () => {
      vigente = false
    }
  }, [])

  return (
    <section className="final__recorrido" aria-labelledby="recorrido-titulo">
      <h2 id="recorrido-titulo" className="final__titulo">
        Tu recorrido
      </h2>
      {estado.tipo === 'cargando' && <p role="status">Cargando tu recorrido…</p>}
      {estado.tipo === 'fallo' && <p className="texto-suave">No pudimos cargar tu recorrido.</p>}
      {estado.tipo === 'listo' && <ResumenDeRecorrido estadisticas={estado.estadisticas} />}
    </section>
  )
}
