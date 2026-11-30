import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import App from './App'
import { leerToken } from './estado/sesion'
import { conSesion, partidaDeEjemplo, respuestaError, respuestaJson, simularFetch, sinSesion } from './test/ayudas'

describe('App', () => {
  let fetchMock: ReturnType<typeof simularFetch>

  beforeEach(() => {
    conSesion()
    fetchMock = simularFetch()
  })

  afterEach(() => {
    vi.unstubAllGlobals()
  })

  /** El navegador no tiene sesión: se muestra el título sin pedir nada. */
  function sinPartida() {
    sinSesion()
  }

  it('sin_partida_muestra_el_titulo_y_pide_apodo', async () => {
    sinPartida()

    render(<App />)

    expect(await screen.findByRole('heading', { level: 1, name: 'The Clean Arch Game' })).toBeInTheDocument()
    expect(screen.getByLabelText('Tu apodo')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Comenzar' })).toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('mientras carga no muestra el titulo', async () => {
    fetchMock.mockReturnValueOnce(new Promise<Response>(() => {}))

    render(<App />)

    expect(await screen.findByRole('status')).toHaveTextContent('Cargando')
    expect(screen.queryByRole('heading', { name: 'The Clean Arch Game' })).not.toBeInTheDocument()
  })

  it('el apodo admite como maximo 20 caracteres', async () => {
    sinPartida()
    render(<App />)

    const campo = await screen.findByLabelText('Tu apodo')

    expect(campo).toHaveAttribute('maxlength', '20')
  })

  it('crear_cuenta_envia_apodo_y_contrasena_guarda_la_sesion_y_sale_del_titulo', async () => {
    sinPartida()
    fetchMock.mockResolvedValueOnce(respuestaJson(200, { token: 'tok-ana', rol: 'JUGADOR', partida: partidaDeEjemplo('Ana') }))
    const usuario = userEvent.setup()
    render(<App />)

    await usuario.type(await screen.findByLabelText('Tu apodo'), '  Ana ')
    await usuario.type(screen.getByLabelText('Tu contraseña'), 'secreta123')
    await usuario.click(screen.getByRole('button', { name: 'Comenzar' }))

    expect(await screen.findByRole('heading', { level: 1, name: /La Cripta del Controller/ })).toBeInTheDocument()
    expect(screen.getByText(/Ana/)).toBeInTheDocument()
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('La Cripta del Controller')
    expect(fetchMock).toHaveBeenCalledTimes(1)
    const [url, init] = fetchMock.mock.calls[0]
    expect(String(url)).toMatch(/\/api\/jugadores$/)
    expect(init?.method).toBe('POST')
    expect(JSON.parse(init!.body as string)).toEqual({ apodo: 'Ana', contrasena: 'secreta123' })
    expect(screen.queryByLabelText('Tu apodo')).not.toBeInTheDocument()
    expect(leerToken()).toBe('tok-ana')
  })

  it('entrar_con_una_cuenta_existente_lleva_a_su_partida', async () => {
    sinPartida()
    fetchMock.mockResolvedValueOnce(respuestaJson(200, { token: 'tok-ana', rol: 'JUGADOR', partida: partidaDeEjemplo('Ana') }))
    const usuario = userEvent.setup()
    render(<App />)

    await usuario.click(await screen.findByRole('button', { name: 'Ya tengo cuenta' }))
    await usuario.type(screen.getByLabelText('Tu apodo'), 'Ana')
    await usuario.type(screen.getByLabelText('Tu contraseña'), 'secreta123')
    await usuario.click(screen.getByRole('button', { name: 'Entrar' }))

    expect(await screen.findByRole('heading', { level: 1, name: /La Cripta del Controller/ })).toBeInTheDocument()
    const [url, init] = fetchMock.mock.calls[0]
    expect(String(url)).toMatch(/\/api\/sesiones$/)
    expect(JSON.parse(init!.body as string)).toEqual({ apodo: 'Ana', contrasena: 'secreta123' })
    expect(leerToken()).toBe('tok-ana')
  })

  it('cerrar_sesion_vuelve_al_titulo_y_olvida_el_token', async () => {
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo('Ana')))
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }))
    const usuario = userEvent.setup()
    render(<App />)

    await usuario.click(await screen.findByRole('button', { name: 'Cerrar sesión' }))

    expect(await screen.findByLabelText('Tu apodo')).toBeInTheDocument()
    expect(leerToken()).toBeNull()
    const [url, init] = fetchMock.mock.calls[1]
    expect(String(url)).toMatch(/\/api\/sesiones\/actual$/)
    expect(init?.method).toBe('DELETE')
    expect(screen.queryByText('Tu sesión terminó. Volvé a entrar.')).not.toBeInTheDocument()
  })

  it('el_boton_de_cerrar_sesion_de_administracion_se_deshabilita_mientras_se_cierra', async () => {
    fetchMock.mockResolvedValueOnce(respuestaError(403, 'prohibido', 'Solo para jugadores'))
    fetchMock.mockResolvedValueOnce(respuestaJson(200, { jugadores: [], pagina: 0, haySiguiente: false }))
    fetchMock.mockReturnValueOnce(new Promise<Response>(() => {}))
    const usuario = userEvent.setup()
    render(<App />)

    await screen.findByText('No hay jugadores con ese apodo.')
    await usuario.click(screen.getByRole('button', { name: 'Cerrar sesión' }))

    expect(screen.getByRole('button', { name: 'Cerrar sesión' })).toBeDisabled()
  })

  it('una_sesion_vencida_vuelve_al_titulo_con_un_aviso_que_se_va_al_enviar_el_formulario', async () => {
    fetchMock.mockResolvedValueOnce(respuestaError(401, 'sin_sesion', 'No hay sesión'))
    const usuario = userEvent.setup()
    render(<App />)

    expect(await screen.findByText('Tu sesión terminó. Volvé a entrar.')).toHaveAttribute('role', 'status')
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(leerToken()).toBeNull()
    expect(fetchMock).toHaveBeenCalledTimes(1)
    fetchMock.mockResolvedValueOnce(respuestaError(401, 'credenciales_invalidas', 'Apodo o contraseña incorrectos'))
    // El formulario ya abre para entrar: quien ve el aviso tiene cuenta.
    expect(screen.queryByRole('button', { name: 'Comenzar' })).not.toBeInTheDocument()
    await usuario.type(screen.getByLabelText('Tu apodo'), 'Ana')
    await usuario.type(screen.getByLabelText('Tu contraseña'), 'equivocada')
    await usuario.click(screen.getByRole('button', { name: 'Entrar' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Apodo o contraseña incorrectos')
    expect(screen.queryByText('Tu sesión terminó. Volvé a entrar.')).not.toBeInTheDocument()
  })

  it('una_sesion_de_administrador_muestra_la_pantalla_de_administracion_y_no_la_sala', async () => {
    fetchMock.mockResolvedValueOnce(respuestaError(403, 'prohibido', 'Solo para jugadores'))
    fetchMock.mockResolvedValueOnce(
      respuestaJson(200, {
        jugadores: [{ id: 'j-1', apodo: 'Ana', calabozoActual: 2, terminada: false, porcentajeDeCriticos: 40, ultimaJugada: null }],
        pagina: 0,
        haySiguiente: false,
      }),
    )
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }))
    const usuario = userEvent.setup()
    render(<App />)

    expect(await screen.findByRole('heading', { level: 1, name: 'Administración' })).toBeInTheDocument()
    expect(await screen.findByRole('table', { name: 'Jugadores' })).toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'La Cripta del Controller' })).not.toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Cerrar sesión' }))

    expect(await screen.findByLabelText('Tu apodo')).toBeInTheDocument()
  })

  it('si_la_sesion_termina_en_la_pantalla_de_administracion_vuelve_al_titulo_con_el_aviso', async () => {
    fetchMock.mockResolvedValueOnce(respuestaError(403, 'prohibido', 'Solo para jugadores'))
    fetchMock.mockResolvedValueOnce(respuestaError(401, 'sin_sesion', 'Sesión vencida'))
    render(<App />)

    expect(await screen.findByText('Tu sesión terminó. Volvé a entrar.')).toBeInTheDocument()
    expect(leerToken()).toBeNull()
  })

  it('sin_conexion_al_crear_la_cuenta_muestra_el_error_en_el_formulario_y_conserva_lo_escrito', async () => {
    sinPartida()
    fetchMock.mockRejectedValueOnce(new TypeError('Failed to fetch'))
    const usuario = userEvent.setup()
    render(<App />)

    await usuario.type(await screen.findByLabelText('Tu apodo'), 'Ana')
    await usuario.type(screen.getByLabelText('Tu contraseña'), 'secreta123')
    await usuario.click(screen.getByRole('button', { name: 'Comenzar' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('No pudimos comunicarnos con el servidor.')
    expect(screen.queryByRole('button', { name: 'Reintentar' })).not.toBeInTheDocument()
    expect(screen.getByLabelText('Tu apodo')).toHaveValue('Ana')
    expect(screen.getByLabelText('Tu contraseña')).toHaveValue('secreta123')
    expect(fetchMock).toHaveBeenCalledTimes(1)
    expect(screen.queryByText('Tu sesión terminó. Volvé a entrar.')).not.toBeInTheDocument()
  })

  it('un_500_al_entrar_muestra_el_error_en_el_formulario_y_conserva_lo_escrito', async () => {
    sinPartida()
    fetchMock.mockResolvedValueOnce(respuestaError(500, 'error_interno', 'Error interno del servidor'))
    const usuario = userEvent.setup()
    render(<App />)

    await usuario.click(await screen.findByRole('button', { name: 'Ya tengo cuenta' }))
    await usuario.type(screen.getByLabelText('Tu apodo'), 'Ana')
    await usuario.type(screen.getByLabelText('Tu contraseña'), 'secreta123')
    await usuario.click(screen.getByRole('button', { name: 'Entrar' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Error interno del servidor')
    expect(screen.queryByRole('button', { name: 'Reintentar' })).not.toBeInTheDocument()
    expect(screen.getByLabelText('Tu apodo')).toHaveValue('Ana')
    expect(screen.getByLabelText('Tu contraseña')).toHaveValue('secreta123')
    expect(fetchMock).toHaveBeenCalledTimes(1)
  })

  it('apodo_vacio_no_envia', async () => {
    sinPartida()
    const usuario = userEvent.setup()
    render(<App />)
    const campo = await screen.findByLabelText('Tu apodo')

    expect(screen.getByRole('button', { name: 'Comenzar' })).toBeDisabled()
    await usuario.type(campo, '   {Enter}')
    await usuario.type(screen.getByLabelText('Tu contraseña'), 'secreta123{Enter}')
    await usuario.click(screen.getByRole('button', { name: 'Comenzar' }))

    expect(fetchMock).not.toHaveBeenCalled()
  })

  it('no_envia_dos_veces_mientras_se_envia', async () => {
    sinPartida()
    let terminar!: (r: Response) => void
    fetchMock.mockReturnValueOnce(new Promise<Response>((resolver) => (terminar = resolver)))
    const usuario = userEvent.setup()
    render(<App />)

    await usuario.type(await screen.findByLabelText('Tu apodo'), 'Ana')
    await usuario.type(screen.getByLabelText('Tu contraseña'), 'secreta123')
    await usuario.click(screen.getByRole('button', { name: 'Comenzar' }))
    await usuario.type(screen.getByLabelText('Tu apodo'), '{Enter}')

    expect(screen.getByRole('button', { name: 'Comenzar' })).toBeDisabled()
    expect(fetchMock).toHaveBeenCalledTimes(1) // un solo POST

    terminar(respuestaJson(200, { token: 'tok-ana', rol: 'JUGADOR', partida: partidaDeEjemplo('Ana') }))
    expect(await screen.findByRole('heading', { level: 1, name: /La Cripta del Controller/ })).toBeInTheDocument()
  })

  it('datos_invalidos_muestra_el_mensaje_del_servidor_junto_al_campo', async () => {
    sinPartida()
    fetchMock.mockResolvedValueOnce(respuestaError(400, 'datos_invalidos', 'El apodo no puede estar vacío'))
    const usuario = userEvent.setup()
    render(<App />)

    await usuario.type(await screen.findByLabelText('Tu apodo'), 'Ana')
    await usuario.type(screen.getByLabelText('Tu contraseña'), 'secreta123')
    await usuario.click(screen.getByRole('button', { name: 'Comenzar' }))

    const alerta = await screen.findByRole('alert')
    expect(alerta).toHaveTextContent('El apodo no puede estar vacío')
    expect(screen.getByLabelText('Tu apodo')).toHaveAccessibleDescription('El apodo no puede estar vacío')
    expect(screen.getByLabelText('Tu apodo')).toHaveValue('Ana')
    expect(screen.getByRole('button', { name: 'Comenzar' })).toBeEnabled()
  })

  it('backend_caido_muestra_reintentar_y_reintenta', async () => {
    fetchMock.mockRejectedValueOnce(new TypeError('Failed to fetch'))
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo('Ana')))
    const usuario = userEvent.setup()
    render(<App />)

    expect(await screen.findByRole('alert')).toBeInTheDocument()
    expect(screen.queryByLabelText('Tu apodo')).not.toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Reintentar' }))

    expect(await screen.findByRole('heading', { level: 1 })).toHaveTextContent('La Cripta del Controller')
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(fetchMock).toHaveBeenCalledTimes(2)
  })

  it('un_500_al_cargar_muestra_reintentar_y_reintentar_vuelve_a_cargar', async () => {
    fetchMock.mockResolvedValueOnce(respuestaError(500, 'error_interno', 'Error interno del servidor'))
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo('Ana')))
    const usuario = userEvent.setup()
    render(<App />)

    expect(await screen.findByRole('alert')).toHaveTextContent('Error interno del servidor')
    await usuario.click(screen.getByRole('button', { name: 'Reintentar' }))

    expect(await screen.findByRole('heading', { level: 1 })).toHaveTextContent('La Cripta del Controller')
    await waitFor(() => expect(screen.queryByRole('alert')).not.toBeInTheDocument())
    expect(fetchMock).toHaveBeenCalledTimes(2)
  })

  it('un_404_sin_cuerpo_de_error_del_servidor_muestra_el_error_y_no_el_titulo', async () => {
    fetchMock.mockResolvedValueOnce(new Response('<html>Not Found</html>', { status: 404 }))

    render(<App />)

    expect(await screen.findByRole('alert')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Reintentar' })).toBeInTheDocument()
    expect(screen.queryByLabelText('Tu apodo')).not.toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'The Clean Arch Game' })).not.toBeInTheDocument()
  })

  it('sin_conexion_el_titulo_de_error_es_Sin_conexion', async () => {
    fetchMock.mockRejectedValueOnce(new TypeError('Failed to fetch'))

    render(<App />)

    expect(await screen.findByRole('heading', { level: 1, name: 'Sin conexión' })).toBeInTheDocument()
  })

  it('un_500_no_dice_que_no_hay_conexion', async () => {
    fetchMock.mockResolvedValueOnce(respuestaError(500, 'error_interno', 'Error interno del servidor'))

    render(<App />)

    expect(await screen.findByRole('heading', { level: 1, name: 'Algo salió mal' })).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Sin conexión' })).not.toBeInTheDocument()
  })

  it('el_titulo_muestra_al_heroe_como_decoracion', async () => {
    sinPartida()
    render(<App />)

    await screen.findByLabelText('Tu apodo')

    expect(document.querySelector('[data-sprite="heroe"]')).toHaveAttribute('aria-hidden', 'true')
  })

  it('cada pantalla tiene un solo h1', async () => {
    sinPartida()
    render(<App />)

    await screen.findByLabelText('Tu apodo')

    expect(screen.getAllByRole('heading', { level: 1 })).toHaveLength(1)
  })
})
