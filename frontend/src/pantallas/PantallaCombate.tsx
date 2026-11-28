import { useEffect, useRef, useState } from 'react'
import type { HechizoLanzado, VistaCombate, VistaPartida, VistaRonda, VistaSituacion } from '../api/tipos'
import { AvisoDeError } from '../componentes/AvisoDeError'
import { BarraDeVida } from '../componentes/BarraDeVida'
import { Codigo } from '../componentes/Codigo'
import { Corazones } from '../componentes/Corazones'
import { enfocarDesdeArriba } from '../componentes/desdeArriba'
import { sinDobleClic } from '../componentes/sinDobleClic'
import { ResultadoDeRonda } from '../componentes/ResultadoDeRonda'
import { Sprite } from '../sprites/Sprite'

interface Props {
  partida: VistaPartida
  combate: VistaCombate
  /** El resultado de la última ronda, hasta que el jugador toca "Continuar". */
  ronda: VistaRonda | null
  lanzado: HechizoLanzado | null
  /** Hay un pedido en vuelo: los botones se deshabilitan. */
  enviando: boolean
  /** Mensaje de un error de la última acción que no es de conexión. */
  error: string | null
  onLanzar: (hechizoId: string) => void
  onContinuar: () => void
  onReintentar: (enemigoId: string) => void
  onVolver: () => void
}

// Se monta de nuevo cuando cambia la situación o el orden de los hechizos (ver `key` en el uso).
function Hechizos({
  situacion,
  enviando,
  onLanzar,
}: {
  situacion: VistaSituacion
  enviando: boolean
  onLanzar: (hechizoId: string) => void
}) {
  const lista = useRef<HTMLUListElement>(null)
  const primero = useRef<HTMLButtonElement>(null)
  const mostrada = useRef(false)
  // El último hechizo lanzado, para devolverle el foco si el pedido falla.
  const [lanzado, setLanzado] = useState<string | null>(null)

  // Un botón deshabilitado no recibe el foco: todo esto espera a que los botones se habiliten.
  useEffect(() => {
    if (enviando) return
    if (!mostrada.current) {
      // Situación nueva: el foco va al primer hechizo, para que teclado y lector de pantalla no
      // queden varados, y se ve el principio de la pantalla, con el enemigo.
      mostrada.current = true
      enfocarDesdeArriba(primero.current)
    } else if (!lista.current?.contains(document.activeElement)) {
      // Volvió un pedido que falló y la situación es la misma: la página queda donde estaba (el aviso
      // se trae solo a la vista) y, si el foco se perdió al deshabilitarse los botones, vuelve al
      // hechizo que se lanzó.
      const boton = lista.current?.querySelector<HTMLButtonElement>(`[data-hechizo="${lanzado}"]`)
      ;(boton ?? primero.current)?.focus({ preventScroll: true })
    }
    // `lanzado` cambia con el clic, junto con `enviando`: esa vuelta sale en el primer `if`.
  }, [enviando, lanzado])

  function lanzar(hechizoId: string) {
    setLanzado(hechizoId)
    onLanzar(hechizoId)
  }

  return (
    <ul ref={lista} className="hechizos" aria-label="Hechizos">
      {situacion.hechizos.map((hechizo, i) => (
        <li key={hechizo.id}>
          <button
            type="button"
            ref={i === 0 ? primero : undefined}
            data-hechizo={hechizo.id}
            className="boton boton--hechizo"
            disabled={enviando}
            // El segundo clic de un doble clic sobre "Continuar" cae acá: no es un hechizo elegido.
            onClick={sinDobleClic(() => lanzar(hechizo.id))}
          >
            {hechizo.nombre}
          </button>
        </li>
      ))}
    </ul>
  )
}

function claveDeSituacion(situacion: VistaSituacion): string {
  return `${situacion.codigo}\n${situacion.hechizos.map((h) => h.id).join(',')}`
}

function FinDelCombate({
  ganado,
  termino,
  enviando,
  onVolver,
  onReintentar,
}: {
  ganado: boolean
  /** Era el último jefe: "volver" lleva al final del juego y no a la sala. */
  termino: boolean
  enviando: boolean
  onVolver: () => void
  onReintentar: () => void
}) {
  const titulo = useRef<HTMLHeadingElement>(null)
  useEffect(() => {
    enfocarDesdeArriba(titulo.current)
  }, [])

  return (
    <section className="resultado">
      <h2 ref={titulo} tabIndex={-1} className="resultado__titulo">
        {ganado ? '¡Enemigo derrotado!' : 'Te quedaste sin corazones'}
      </h2>
      <p className="texto-largo">
        {ganado
          ? 'Despejaste el camino: el enemigo ya no está en la sala.'
          : 'El enemigo resistió. Podés volver a intentarlo desde el principio.'}
      </p>
      {/* Los tres botones ignoran el segundo clic de un doble clic sobre "Continuar", que caería acá. */}
      {ganado ? (
        <button type="button" className="boton" onClick={sinDobleClic(onVolver)}>
          {termino ? 'Ver el final' : 'Volver a la sala'}
        </button>
      ) : (
        <>
          <button type="button" className="boton" disabled={enviando} onClick={sinDobleClic(onReintentar)}>
            Reintentar
          </button>
          {/* En una partida terminada la revancha es opcional: perderla no impide ver el final. */}
          {termino && (
            <button type="button" className="boton boton--secundario" onClick={sinDobleClic(onVolver)}>
              Ver el final
            </button>
          )}
        </>
      )}
    </section>
  )
}

export function PantallaCombate({
  partida,
  combate,
  ronda,
  lanzado,
  enviando,
  error,
  onLanzar,
  onContinuar,
  onReintentar,
  onVolver,
}: Props) {
  const enemigo = partida.calabozo.enemigos.find((e) => e.id === combate.enemigoId)
  const enCurso = combate.estado === 'EN_CURSO'

  // Las animaciones salen del resultado que se está mostrando: aparecen con cada resultado nuevo
  // (entre uno y otro el jugador tocó "Continuar" y la clase se fue) y no con otro dibujado.
  const retrato = [
    'retrato',
    'retrato--combate',
    enemigo !== undefined && enemigo.tipo !== 'MENOR' ? 'retrato--jefe' : '',
    ronda !== null && ronda.danio > 0 ? 'retrato--golpeado' : '',
    combate.estado === 'GANADO' ? 'retrato--vencido' : '',
  ]
  const perdioUnCorazon = ronda !== null && ronda.efectividad === 'ERROR'

  return (
    <main className="pantalla" data-calabozo={partida.calabozo.numero}>
      <header className="combate__cabecera">
        <div className={retrato.filter(Boolean).join(' ')}>
          <Sprite id={combate.enemigoId} etiqueta={enemigo?.nombre} />
        </div>
        <div className="combate__titulos">
          <h1 className="titulo-pantalla">{enemigo?.nombre ?? combate.enemigoId}</h1>
          {enemigo && <p className="enemigo__concepto">{enemigo.concepto}</p>}
        </div>
        <div className="combate__estado">
          <BarraDeVida actual={combate.vidaEnemigo} maxima={combate.vidaMaxima} />
          <Corazones restantes={combate.corazones} maximos={combate.corazonesMaximos} recienPerdido={perdioUnCorazon} />
        </div>
      </header>
      {error && <AvisoDeError mensaje={error} />}
      {ronda !== null ? (
        <ResultadoDeRonda ronda={ronda} lanzado={lanzado} onContinuar={onContinuar} />
      ) : enCurso && combate.situacion !== null ? (
        <div className="situacion">
          <p className="texto-largo">{combate.situacion.contexto}</p>
          <Codigo fuente={combate.situacion.codigo} />
          <Hechizos
            key={claveDeSituacion(combate.situacion)}
            situacion={combate.situacion}
            enviando={enviando}
            onLanzar={onLanzar}
          />
        </div>
      ) : (
        <FinDelCombate
          ganado={combate.estado === 'GANADO'}
          termino={partida.terminada}
          enviando={enviando}
          onVolver={onVolver}
          onReintentar={() => onReintentar(combate.enemigoId)}
        />
      )}
    </main>
  )
}
