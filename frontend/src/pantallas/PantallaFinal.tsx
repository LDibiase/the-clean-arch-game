import { useEffect, useRef, type ReactNode } from 'react'
import type { VistaPartida } from '../api/tipos'
import { AvisoDeError } from '../componentes/AvisoDeError'
import { enfocarDesdeArriba } from '../componentes/desdeArriba'
import { TuRecorrido } from '../componentes/TuRecorrido'
import { finales, mapaDelTesoro } from '../contenido/finales'
import { Sprite } from '../sprites/Sprite'

interface Props {
  partida: VistaPartida
  /** Hay un pedido en vuelo: el botón de revancha se deshabilita. */
  enviando: boolean
  /** Mensaje de un error de la última acción que no es de conexión. */
  error: string | null
  onRevancha: (enemigoId: string) => void
  onVerSala: () => void
  /** El servidor ya no reconoce la sesión (la pidió "Tu recorrido"). */
  onSesionTerminada: () => void
}

/**
 * La URL del repositorio sin barras ni `.git` al final, o null si el servidor no la configuró o no es
 * una dirección http(s): nunca se arma un enlace con otro esquema (por ejemplo `javascript:`).
 */
function repoSinBarra(repoUrl: string | null): string | null {
  const limpia = (repoUrl ?? '').trim().replace(/\/+$/, '').replace(/\.git$/, '').replace(/\/+$/, '')
  try {
    const { protocol } = new URL(limpia)
    return protocol === 'http:' || protocol === 'https:' ? limpia : null
  } catch {
    return null
  }
}

/** Una ruta con extensión (README.md) es un archivo: GitHub la sirve bajo `blob`, no `tree`. */
function urlDeRuta(repo: string, ruta: string): string {
  const ultimo = ruta.slice(ruta.lastIndexOf('/') + 1)
  const esArchivo = /\.[A-Za-z0-9]+$/.test(ultimo)
  return `${repo}/${esArchivo ? 'blob' : 'tree'}/main/${ruta}`
}

function EnlaceExterno({ href, children }: { href: string; children: ReactNode }) {
  return (
    <a href={href} target="_blank" rel="noopener noreferrer">
      {children}
      <span className="solo-lectores"> (se abre en una pestaña nueva)</span>
    </a>
  )
}

function Lista({ titulo, items }: { titulo: string; items: string[] }) {
  return (
    <div className="final__lista">
      <h3 className="subtitulo">{titulo}</h3>
      <ul>
        {items.map((item) => (
          <li key={item}>{item}</li>
        ))}
      </ul>
    </div>
  )
}

export function PantallaFinal({ partida, enviando, error, onRevancha, onVerSala, onSesionTerminada }: Props) {
  const titulo = useRef<HTMLHeadingElement>(null)
  useEffect(() => {
    enfocarDesdeArriba(titulo.current)
  }, [])

  const repo = repoSinBarra(partida.repoUrl)
  const final = partida.caminoElegido === null ? null : finales[partida.caminoElegido]
  const jefe = partida.calabozo.enemigos.find((e) => e.tipo === 'BOSS_FINAL')

  return (
    <main className="pantalla final" data-calabozo={partida.calabozo.numero}>
      {/* Decorativa: el aprendiz frente a El Monolito ya vencido. */}
      <div className="final__escena">
        <div className="retrato retrato--final">
          <Sprite id="heroe" />
        </div>
        <div className="retrato retrato--final retrato--vencido">
          <Sprite id={jefe?.id ?? 'c6-monolito'} />
        </div>
      </div>
      <h1 ref={titulo} tabIndex={-1} className="titulo-pantalla">
        ¡Lo lograste, {partida.apodo}!
      </h1>
      {error && <AvisoDeError mensaje={error} />}

      {final && (
        <section className="final__camino" aria-labelledby="final-titulo">
          <h2 id="final-titulo" className="final__titulo">
            {final.titulo}
          </h2>
          <p className="texto-largo">{final.texto}</p>
          <div className="final__listas">
            <Lista titulo="Se gana" items={final.seGana} />
            <Lista titulo="Se paga" items={final.sePaga} />
          </div>
        </section>
      )}

      <TuRecorrido onSesionTerminada={onSesionTerminada} />

      <section className="final__tesoro" aria-labelledby="tesoro-titulo">
        <h2 id="tesoro-titulo" className="final__titulo">
          El tesoro: el repositorio
        </h2>
        <p className="texto-largo">
          Este juego está hecho con la arquitectura que enseña: el repositorio es el ejemplo completo, y es tuyo.
          Cada jefe que venciste tiene su concepto aplicado en una carpeta.
        </p>
        {repo ? (
          <p>
            <EnlaceExterno href={repo}>Abrir el repositorio</EnlaceExterno>
          </p>
        ) : (
          <p className="texto-suave">
            El enlace al repositorio no está configurado en este servidor. Las carpetas del mapa son las del
            repositorio del juego.
          </p>
        )}

        <h3 className="subtitulo">Mapa del tesoro</h3>
        <ol className="mapa">
          {mapaDelTesoro.map((fila) => (
            <li key={fila.boss} className="mapa__fila">
              <h4 className="mapa__boss">{fila.boss}</h4>
              <dl className="mapa__datos">
                <div>
                  <dt>Concepto</dt>
                  <dd>{fila.concepto}</dd>
                </div>
                <div>
                  <dt>Dónde mirar</dt>
                  <dd>
                    <ul className="mapa__rutas">
                      {fila.rutas.map((ruta) => (
                        <li key={ruta} className="mapa__ruta">
                          {repo ? <EnlaceExterno href={urlDeRuta(repo, ruta)}>{ruta}</EnlaceExterno> : ruta}
                        </li>
                      ))}
                    </ul>
                  </dd>
                </div>
                <div>
                  <dt>Qué mirar</dt>
                  <dd>{fila.queMirar}</dd>
                </div>
              </dl>
            </li>
          ))}
        </ol>
      </section>

      <div className="final__acciones">
        {jefe?.disponible && (
          <button type="button" className="boton boton--texto" disabled={enviando} onClick={() => onRevancha(jefe.id)}>
            Enfrentar a {jefe.nombre} por el otro camino
          </button>
        )}
        <button type="button" className="boton boton--secundario" onClick={onVerSala}>
          Ver la sala
        </button>
      </div>
    </main>
  )
}
