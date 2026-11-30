import { useState, type FormEvent } from 'react'
import { useMostrarElPrincipio } from '../componentes/desdeArriba'
import { Sprite } from '../sprites/Sprite'

const LARGO_MAXIMO_APODO = 20
const LARGO_MINIMO_CONTRASENA = 8
const LARGO_MAXIMO_CONTRASENA = 64

type Modo = 'crear' | 'entrar'

interface Props {
  enviando: boolean
  /** Mensaje del servidor si rechazó el formulario (datos, credenciales o demasiados intentos). */
  error: string | null
  /** Un aviso que no es un error de este formulario, por ejemplo que la sesión terminó. */
  aviso: string | null
  onCrear: (apodo: string, contrasena: string) => void
  onEntrar: (apodo: string, contrasena: string) => void
}

export function PantallaTitulo({ enviando, error, aviso, onCrear, onEntrar }: Props) {
  const pantalla = useMostrarElPrincipio<HTMLElement>()
  // Con un aviso (la sesión terminó) quien llega ya tiene cuenta: el formulario abre para entrar.
  const [modo, setModo] = useState<Modo>(aviso ? 'entrar' : 'crear')
  const [apodo, setApodo] = useState('')
  const [contrasena, setContrasena] = useState('')
  // El error que el jugador ya dejó atrás al cambiar de modo; se vuelve a mostrar al enviar de nuevo.
  const [errorDescartado, setErrorDescartado] = useState<string | null>(null)
  const apodoLimpio = apodo.trim()
  const creando = modo === 'crear'
  const contrasenaValida = creando ? contrasena.length >= LARGO_MINIMO_CONTRASENA : contrasena !== ''
  const puedeEnviar = apodoLimpio !== '' && contrasenaValida && !enviando
  const errorVisible = error !== null && error !== errorDescartado ? error : null

  function enviar(evento: FormEvent) {
    evento.preventDefault()
    // Con el botón deshabilitado el navegador no envía el formulario (ni con Enter).
    setErrorDescartado(null)
    if (creando) {
      onCrear(apodoLimpio, contrasena)
    } else {
      onEntrar(apodoLimpio, contrasena)
    }
  }

  function cambiarModo() {
    setErrorDescartado(error)
    setModo(creando ? 'entrar' : 'crear')
  }

  const descripcionDeContrasena = [creando ? 'ayuda-contrasena' : null, errorVisible ? 'error-formulario' : null]
    .filter(Boolean)
    .join(' ')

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
        {aviso && (
          <p role="status" className="texto-largo">
            {aviso}
          </p>
        )}
        <label htmlFor="apodo">Tu apodo</label>
        <input
          id="apodo"
          name="apodo"
          type="text"
          autoComplete="username"
          maxLength={LARGO_MAXIMO_APODO}
          value={apodo}
          onChange={(e) => setApodo(e.target.value)}
          aria-describedby={errorVisible ? 'error-formulario' : undefined}
          aria-invalid={errorVisible ? true : undefined}
        />
        <label htmlFor="contrasena">Tu contraseña</label>
        <input
          id="contrasena"
          name="contrasena"
          type="password"
          autoComplete={creando ? 'new-password' : 'current-password'}
          maxLength={LARGO_MAXIMO_CONTRASENA}
          value={contrasena}
          onChange={(e) => setContrasena(e.target.value)}
          aria-describedby={descripcionDeContrasena || undefined}
          aria-invalid={errorVisible ? true : undefined}
        />
        {creando && (
          <p id="ayuda-contrasena" className="texto-largo">
            Entre {LARGO_MINIMO_CONTRASENA} y {LARGO_MAXIMO_CONTRASENA} caracteres
          </p>
        )}
        {errorVisible && (
          <p id="error-formulario" role="alert" className="mensaje-error">
            {errorVisible}
          </p>
        )}
        <button type="submit" className="boton" disabled={!puedeEnviar}>
          {creando ? 'Comenzar' : 'Entrar'}
        </button>
        <button type="button" className="boton boton--texto" onClick={cambiarModo}>
          {creando ? 'Ya tengo cuenta' : 'Quiero crear una cuenta'}
        </button>
      </form>
    </main>
  )
}
