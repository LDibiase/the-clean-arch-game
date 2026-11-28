import type { VistaEnemigo, VistaPartida } from '../api/tipos'
import { Sprite } from '../sprites/Sprite'

interface Props {
  partida: VistaPartida
  /** Hay un pedido en vuelo: los botones se deshabilitan. */
  enviando: boolean
  /** Mensaje de un error de la última acción que no es de conexión. */
  error: string | null
  onEnfrentar: (enemigoId: string) => void
  onBajar: () => void
  /** Solo con la partida terminada: vuelve a la pantalla del final. */
  onVerFinal?: () => void
}

function etiquetaDeTipo(tipo: VistaEnemigo['tipo']): string | null {
  if (tipo === 'BOSS') return 'Jefe'
  if (tipo === 'BOSS_FINAL') return 'Jefe final'
  return null
}

interface FilaProps {
  enemigo: VistaEnemigo
  enviando: boolean
  onEnfrentar: (enemigoId: string) => void
}

function FilaDeEnemigo({ enemigo, enviando, onEnfrentar }: FilaProps) {
  const jefe = etiquetaDeTipo(enemigo.tipo)
  const idNombre = `nombre-${enemigo.id}`
  const clases = ['enemigo', jefe ? 'enemigo--jefe' : '', enemigo.vencido ? 'enemigo--vencido' : '']
  return (
    <li className={clases.filter(Boolean).join(' ')}>
      <Sprite id={enemigo.id} escala={enemigo.tipo === 'MENOR' ? 4 : 3} />
      <div className="enemigo__datos">
        {jefe && <span className="insignia insignia--jefe">{jefe}</span>}
        <h2 id={idNombre} className="enemigo__nombre">
          {enemigo.nombre}
        </h2>
        <p className="enemigo__concepto">{enemigo.concepto}</p>
        {enemigo.vencido && <span className="insignia">Vencido</span>}
        {!enemigo.vencido && !enemigo.disponible && <span className="insignia">Bloqueado</span>}
        {enemigo.disponible && (
          <button
            type="button"
            className="boton"
            aria-describedby={idNombre}
            disabled={enviando}
            onClick={() => onEnfrentar(enemigo.id)}
          >
            Enfrentar
          </button>
        )}
      </div>
    </li>
  )
}

export function PantallaCalabozo({ partida, enviando, error, onEnfrentar, onBajar, onVerFinal }: Props) {
  const { calabozo } = partida
  return (
    <main className="pantalla">
      <p className="sobretitulo">
        Calabozo {calabozo.numero} de {calabozo.total} · Aprendiz: {partida.apodo}
      </p>
      <h1 className="titulo-pantalla">{calabozo.nombre}</h1>
      <p className="texto-largo">{calabozo.introduccion}</p>
      {error && (
        <p role="alert" className="mensaje-error">
          {error}
        </p>
      )}
      <ol className="enemigos">
        {calabozo.enemigos.map((enemigo) => (
          <FilaDeEnemigo key={enemigo.id} enemigo={enemigo} enviando={enviando} onEnfrentar={onEnfrentar} />
        ))}
      </ol>
      {onVerFinal && (
        <button type="button" className="boton" onClick={onVerFinal}>
          Ver el final
        </button>
      )}
      {partida.puedeBajar && (
        <button type="button" className="boton" disabled={enviando} onClick={onBajar}>
          Bajar al siguiente calabozo
        </button>
      )}
    </main>
  )
}
