import { useEffect, useRef } from 'react'
import type { HechizoLanzado, VistaCombate, VistaPartida, VistaRonda, VistaSituacion } from '../api/tipos'
import { BarraDeVida } from '../componentes/BarraDeVida'
import { Codigo } from '../componentes/Codigo'
import { Corazones } from '../componentes/Corazones'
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

// Se monta de nuevo cuando cambia la situación o el orden de los hechizos (ver `key` en el uso): el
// foco va al primer hechizo para que teclado y lector de pantalla no queden varados.
function Hechizos({
  situacion,
  enviando,
  onLanzar,
}: {
  situacion: VistaSituacion
  enviando: boolean
  onLanzar: (hechizoId: string) => void
}) {
  const primero = useRef<HTMLButtonElement>(null)
  // Un botón deshabilitado no recibe el foco: si la pantalla se monta con un pedido en vuelo, el foco
  // se da cuando los botones se habilitan.
  useEffect(() => {
    if (!enviando) primero.current?.focus()
  }, [enviando])

  return (
    <ul className="hechizos" aria-label="Hechizos">
      {situacion.hechizos.map((hechizo, i) => (
        <li key={hechizo.id}>
          <button
            type="button"
            ref={i === 0 ? primero : undefined}
            className="boton boton--hechizo"
            disabled={enviando}
            // El segundo clic de un doble clic sobre "Continuar" cae acá: no es un hechizo elegido.
            onClick={sinDobleClic(() => onLanzar(hechizo.id))}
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
    titulo.current?.focus()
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

  return (
    <main className="pantalla">
      <header className="combate__enemigo">
        <Sprite id={combate.enemigoId} escala={enemigo?.tipo === 'MENOR' ? 6 : 4} etiqueta={enemigo?.nombre} />
        <div className="combate__datos">
          <h1 className="titulo-pantalla">{enemigo?.nombre ?? combate.enemigoId}</h1>
          {enemigo && <p className="enemigo__concepto">{enemigo.concepto}</p>}
          <BarraDeVida actual={combate.vidaEnemigo} maxima={combate.vidaMaxima} />
          <Corazones restantes={combate.corazones} maximos={combate.corazonesMaximos} />
        </div>
      </header>
      {error && (
        <p role="alert" className="mensaje-error">
          {error}
        </p>
      )}
      {ronda !== null ? (
        <ResultadoDeRonda ronda={ronda} lanzado={lanzado} onContinuar={onContinuar} />
      ) : enCurso && combate.situacion !== null ? (
        <>
          <p className="texto-largo">{combate.situacion.contexto}</p>
          <Codigo fuente={combate.situacion.codigo} />
          <Hechizos
            key={claveDeSituacion(combate.situacion)}
            situacion={combate.situacion} enviando={enviando}
            onLanzar={onLanzar}
          />
        </>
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
