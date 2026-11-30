import { useState, type FormEvent } from 'react'
import { ResumenDeRecorrido } from '../componentes/ResumenDeRecorrido'
import { useAdmin, type Admin } from '../estado/useAdmin'

const LARGO_MAXIMO_BUSQUEDA = 20
const LARGO_MINIMO_CONTRASENA = 8
const LARGO_MAXIMO_CONTRASENA = 64

interface Props {
  /** Hay un pedido de sesión en vuelo (por ejemplo, el de cerrarla). */
  enviando: boolean
  onCerrarSesion: () => void
  /** El servidor ya no reconoce la sesión: se sigue el camino general (volver al título con el aviso). */
  onSesionTerminada: () => void
}

function fechaCorta(iso: string | null): string {
  if (iso === null) return '—'
  return new Date(iso).toLocaleDateString('es-AR', { day: '2-digit', month: '2-digit', year: 'numeric' })
}

function TablaDeJugadores({ admin }: { admin: Admin }) {
  const { jugadores, pagina, haySiguiente, cargando } = admin
  if (jugadores === null) return cargando ? <p role="status">Cargando…</p> : null
  if (jugadores.length === 0) return <p>No hay jugadores con ese apodo.</p>
  return (
    <>
      <div className="admin__tabla">
        <table>
          <caption>Jugadores</caption>
          <thead>
            <tr>
              <th scope="col">Apodo</th>
              <th scope="col">Calabozo</th>
              <th scope="col">Terminó</th>
              <th scope="col">Críticos</th>
              <th scope="col">Última jugada</th>
            </tr>
          </thead>
          <tbody>
            {jugadores.map((jugador) => (
              <tr key={jugador.id}>
                <th scope="row">
                  <button type="button" className="boton boton--texto" onClick={() => admin.elegir(jugador)}>
                    {jugador.apodo}
                  </button>
                </th>
                <td>{jugador.calabozoActual}</td>
                <td>{jugador.terminada ? 'sí' : 'no'}</td>
                <td>{jugador.porcentajeDeCriticos} %</td>
                <td>{fechaCorta(jugador.ultimaJugada)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <div className="admin__paginas">
        <button type="button" className="boton boton--secundario" disabled={pagina === 0 || cargando} onClick={() => admin.irAPagina(pagina - 1)}>
          Anterior
        </button>
        <span>Página {pagina + 1}</span>
        <button type="button" className="boton boton--secundario" disabled={!haySiguiente || cargando} onClick={() => admin.irAPagina(pagina + 1)}>
          Siguiente
        </button>
      </div>
    </>
  )
}

function FormularioDeContrasena({ admin }: { admin: Admin }) {
  const [valor, setValor] = useState('')
  const { contrasena, elegido } = admin
  const enviando = contrasena.tipo === 'enviando'
  const puedeEnviar = valor.length >= LARGO_MINIMO_CONTRASENA && valor.length <= LARGO_MAXIMO_CONTRASENA && !enviando

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (!puedeEnviar) return
    if (await admin.reiniciarContrasena(valor)) setValor('')
  }

  return (
    <form onSubmit={(e) => void enviar(e)} className="formulario">
      <h3 className="admin__subtitulo">Poner una contraseña temporal</h3>
      <label htmlFor="contrasena-temporal">Contraseña temporal</label>
      <input
        id="contrasena-temporal"
        name="contrasena-temporal"
        type="password"
        autoComplete="new-password"
        minLength={LARGO_MINIMO_CONTRASENA}
        maxLength={LARGO_MAXIMO_CONTRASENA}
        value={valor}
        onChange={(e) => setValor(e.target.value)}
        aria-describedby={contrasena.tipo === 'fallo' ? 'error-contrasena' : 'ayuda-contrasena-temporal'}
        aria-invalid={contrasena.tipo === 'fallo' ? true : undefined}
      />
      <p id="ayuda-contrasena-temporal">
        Entre {LARGO_MINIMO_CONTRASENA} y {LARGO_MAXIMO_CONTRASENA} caracteres. Cierra las sesiones abiertas de {elegido?.apodo}.
      </p>
      {contrasena.tipo === 'fallo' && (
        <p id="error-contrasena" role="alert" className="mensaje-error">
          {contrasena.mensaje}
        </p>
      )}
      {contrasena.tipo === 'hecho' && (
        <p role="status">Listo. Pasale la contraseña nueva a {contrasena.apodo}; sus sesiones abiertas se cerraron.</p>
      )}
      <button type="submit" className="boton" disabled={!puedeEnviar}>
        Guardar
      </button>
    </form>
  )
}

function Detalle({ admin }: { admin: Admin }) {
  const { elegido, estadisticas, error } = admin
  return (
    <section aria-labelledby="admin-jugador">
      <button type="button" className="boton boton--secundario" onClick={admin.volverALaLista}>
        Volver a la lista
      </button>
      <h2 id="admin-jugador" className="admin__subtitulo">
        {elegido?.apodo}
      </h2>
      {error !== null && (
        <p role="alert" className="mensaje-error">
          {error}
        </p>
      )}
      {estadisticas === null && error === null && <p role="status">Cargando…</p>}
      {estadisticas !== null && <ResumenDeRecorrido estadisticas={estadisticas} />}
      <FormularioDeContrasena admin={admin} />
    </section>
  )
}

/** La pantalla del administrador: busca jugadores por apodo, mira sus estadísticas y les pone una contraseña temporal. */
export function PantallaAdmin({ enviando, onCerrarSesion, onSesionTerminada }: Props) {
  const admin = useAdmin({ onSesionTerminada })

  return (
    <main className="pantalla admin">
      <h1 className="titulo-pantalla">Administración</h1>
      {admin.elegido === null ? (
        <section aria-label="Jugadores">
          <label htmlFor="buscar-jugador">Buscar por apodo</label>
          <input
            id="buscar-jugador"
            name="buscar"
            type="search"
            autoComplete="off"
            maxLength={LARGO_MAXIMO_BUSQUEDA}
            value={admin.buscar}
            onChange={(e) => admin.cambiarBusqueda(e.target.value)}
          />
          {admin.error !== null && (
            <p role="alert" className="mensaje-error">
              {admin.error}
            </p>
          )}
          <TablaDeJugadores admin={admin} />
        </section>
      ) : (
        <Detalle admin={admin} />
      )}
      <button type="button" className="boton boton--secundario" disabled={enviando} onClick={onCerrarSesion}>
        Cerrar sesión
      </button>
    </main>
  )
}
