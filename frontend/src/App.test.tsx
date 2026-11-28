import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import App from './App'
import { olvidarJugador } from './estado/jugadorId'
import { partidaDeEjemplo, respuestaError, respuestaJson, simularFetch } from './test/ayudas'

describe('App', () => {
  let fetchMock: ReturnType<typeof simularFetch>

  beforeEach(() => {
    olvidarJugador()
    fetchMock = simularFetch()
  })

  afterEach(() => {
    vi.unstubAllGlobals()
  })

  function sinPartida() {
    fetchMock.mockResolvedValueOnce(respuestaError(404, 'no_encontrado', 'Jugador no registrado'))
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

  it('registrar_envia_el_apodo_y_sale_del_titulo', async () => {
    sinPartida()
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo('Ana')))
    const usuario = userEvent.setup()
    render(<App />)

    await usuario.type(await screen.findByLabelText('Tu apodo'), '  Ana ')
    await usuario.click(screen.getByRole('button', { name: 'Comenzar' }))

    expect(await screen.findByRole('heading', { level: 1, name: /La Cripta del Controller/ })).toBeInTheDocument()
    expect(screen.getByText(/Ana/)).toBeInTheDocument()
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('La Cripta del Controller')
    const [url, init] = fetchMock.mock.calls[1]
    expect(String(url)).toMatch(/\/api\/jugadores$/)
    expect(init?.method).toBe('POST')
    expect(JSON.parse(init!.body as string)).toEqual({ apodo: 'Ana' })
    expect(screen.queryByLabelText('Tu apodo')).not.toBeInTheDocument()
  })

  it('apodo_vacio_no_envia', async () => {
    sinPartida()
    const usuario = userEvent.setup()
    render(<App />)
    const campo = await screen.findByLabelText('Tu apodo')

    expect(screen.getByRole('button', { name: 'Comenzar' })).toBeDisabled()
    await usuario.type(campo, '   {Enter}')
    await usuario.click(screen.getByRole('button', { name: 'Comenzar' }))

    expect(fetchMock).toHaveBeenCalledTimes(1) // solo el GET inicial
  })

  it('no_envia_dos_veces_mientras_se_envia', async () => {
    sinPartida()
    let terminar!: (r: Response) => void
    fetchMock.mockReturnValueOnce(new Promise<Response>((resolver) => (terminar = resolver)))
    const usuario = userEvent.setup()
    render(<App />)

    await usuario.type(await screen.findByLabelText('Tu apodo'), 'Ana')
    await usuario.click(screen.getByRole('button', { name: 'Comenzar' }))
    await usuario.type(screen.getByLabelText('Tu apodo'), '{Enter}')

    expect(screen.getByRole('button', { name: 'Comenzar' })).toBeDisabled()
    expect(fetchMock).toHaveBeenCalledTimes(2) // GET inicial + un solo POST

    terminar(respuestaJson(200, partidaDeEjemplo('Ana')))
    expect(await screen.findByRole('heading', { level: 1, name: /La Cripta del Controller/ })).toBeInTheDocument()
  })

  it('datos_invalidos_muestra_el_mensaje_del_servidor_junto_al_campo', async () => {
    sinPartida()
    fetchMock.mockResolvedValueOnce(respuestaError(400, 'datos_invalidos', 'El apodo no puede estar vacío'))
    const usuario = userEvent.setup()
    render(<App />)

    await usuario.type(await screen.findByLabelText('Tu apodo'), 'Ana')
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
    sinPartida()
    const usuario = userEvent.setup()
    render(<App />)

    expect(await screen.findByRole('alert')).toHaveTextContent('Error interno del servidor')
    await usuario.click(screen.getByRole('button', { name: 'Reintentar' }))

    expect(await screen.findByLabelText('Tu apodo')).toBeInTheDocument()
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
