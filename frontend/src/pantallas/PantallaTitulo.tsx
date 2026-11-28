import { useState, type FormEvent } from 'react'
import { useMostrarElPrincipio } from '../componentes/desdeArriba'
import { Sprite } from '../sprites/Sprite'

const LARGO_MAXIMO_APODO = 20

interface Props {
  enviando: boolean
  /** Mensaje del servidor si rechazó el apodo. */
  error: string | null
  onComenzar: (apodo: string) => void
}

export function PantallaTitulo({ enviando, error, onComenzar }: Props) {
  const pantalla = useMostrarElPrincipio<HTMLElement>()
  const [apodo, setApodo] = useState('')
  const apodoLimpio = apodo.trim()
  const puedeEnviar = apodoLimpio !== '' && !enviando

  function enviar(evento: FormEvent) {
    evento.preventDefault()
    // Con el botón deshabilitado el navegador no envía el formulario (ni con Enter).
    onComenzar(apodoLimpio)
  }

  return (
    <main ref={pantalla} className="pantalla pantalla--titulo">
      <div className="portada">
        <div className="retrato retrato--titulo">
          <Sprite id="heroe" />
        </div>
        <h1 className="titulo-juego">The Clean Arch Game</h1>
      </div>
      <p className="texto-largo">
        Bajo la Academia yace el Gran Registro, el libro encantado donde se anotaban notas,
        asistencias y boletines.
      </p>
      <p className="texto-largo">
        Con los años se corrompió hasta volverse El Monolito. Sos aprendiz de Arquitecto/a: bajá
        calabozo por calabozo para liberarlo.
      </p>
      <form onSubmit={enviar} className="formulario">
        <label htmlFor="apodo">Tu apodo</label>
        <input
          id="apodo"
          name="apodo"
          type="text"
          autoComplete="nickname"
          maxLength={LARGO_MAXIMO_APODO}
          value={apodo}
          onChange={(e) => setApodo(e.target.value)}
          aria-describedby={error ? 'error-apodo' : undefined}
          aria-invalid={error ? true : undefined}
        />
        {error && (
          <p id="error-apodo" role="alert" className="mensaje-error">
            {error}
          </p>
        )}
        <button type="submit" className="boton" disabled={!puedeEnviar}>
          Comenzar
        </button>
      </form>
    </main>
  )
}
