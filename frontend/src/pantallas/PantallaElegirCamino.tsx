import { useEffect, useRef } from 'react'
import type { Camino, VistaCombate, VistaPartida } from '../api/tipos'
import { AvisoDeError } from '../componentes/AvisoDeError'
import { BarraDeVida } from '../componentes/BarraDeVida'
import { Corazones } from '../componentes/Corazones'
import { enfocarDesdeArriba } from '../componentes/desdeArriba'
import { tarjetasDeCamino } from '../contenido/finales'
import { Sprite } from '../sprites/Sprite'

interface Props {
  partida: VistaPartida
  combate: VistaCombate
  /** Hay un pedido en vuelo: los botones se deshabilitan. */
  enviando: boolean
  /** Mensaje de un error de la última acción que no es de conexión. */
  error: string | null
  onElegir: (camino: Camino) => void
}

// Las dos tarjetas son iguales en estructura y orden de lectura: el juego no recomienda ninguna.
const CAMINOS: Camino[] = ['ESTRANGULAR', 'REFACTOR_INTERNO']

export function PantallaElegirCamino({ partida, combate, enviando, error, onElegir }: Props) {
  const enemigo = partida.calabozo.enemigos.find((e) => e.id === combate.enemigoId)
  const nombre = enemigo?.nombre ?? combate.enemigoId
  const jefe = enemigo !== undefined && enemigo.tipo !== 'MENOR'

  // El foco va al título y no a una tarjeta: ninguna opción parte con ventaja.
  const titulo = useRef<HTMLHeadingElement>(null)
  useEffect(() => {
    enfocarDesdeArriba(titulo.current)
  }, [])

  return (
    <main className="pantalla" data-calabozo={partida.calabozo.numero}>
      <header className="combate__cabecera">
        <div className={jefe ? 'retrato retrato--combate retrato--jefe' : 'retrato retrato--combate'}>
          <Sprite id={combate.enemigoId} etiqueta={nombre} />
        </div>
        <div className="combate__titulos">
          <h1 ref={titulo} tabIndex={-1} className="titulo-pantalla">
            {nombre}: elegí el camino
          </h1>
        </div>
        <div className="combate__estado">
          <BarraDeVida actual={combate.vidaEnemigo} maxima={combate.vidaMaxima} />
          <Corazones restantes={combate.corazones} maximos={combate.corazonesMaximos} />
        </div>
      </header>
      <p className="texto-largo">
        Lo que tienen en común los dos caminos ya está hecho. Ahora {nombre} se migra por uno de ellos: los
        dos funcionan y los dos cuestan algo. Elegí el que quieras.
      </p>
      {error && <AvisoDeError mensaje={error} />}
      <ul className="caminos">
        {CAMINOS.map((camino) => {
          const tarjeta = tarjetasDeCamino[camino]
          return (
            <li key={camino} className="camino">
              <h2 className="camino__titulo">
                {tarjeta.titulo}
              </h2>
              <p>
                <span className="camino__etiqueta">Qué es: </span>
                {tarjeta.queEs}
              </p>
              <p>
                <span className="camino__etiqueta">Qué cuesta: </span>
                {tarjeta.queCuesta}
              </p>
              <button
                type="button"
                className="boton"
                aria-label={`Elegir ${tarjeta.titulo}`}
                disabled={enviando}
                onClick={() => onElegir(camino)}
              >
                Elegir
              </button>
            </li>
          )
        })}
      </ul>
    </main>
  )
}
