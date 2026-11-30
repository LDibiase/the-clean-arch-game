import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { PantallaTitulo } from './PantallaTitulo'

function montar(parcial: Partial<Parameters<typeof PantallaTitulo>[0]> = {}) {
  const onCrear = vi.fn()
  const onEntrar = vi.fn()
  render(<PantallaTitulo enviando={false} error={null} aviso={null} onCrear={onCrear} onEntrar={onEntrar} {...parcial} />)
  return { onCrear, onEntrar, usuario: userEvent.setup() }
}

describe('PantallaTitulo', () => {
  describe('modo crear cuenta (el de entrada)', () => {
    it('pide apodo y contrasena, con la ayuda del largo y los autocompletados de una cuenta nueva', () => {
      montar()

      const apodo = screen.getByLabelText('Tu apodo')
      const contrasena = screen.getByLabelText('Tu contraseña')
      expect(apodo).toHaveAttribute('autocomplete', 'username')
      expect(apodo).toHaveAttribute('maxlength', '20')
      expect(contrasena).toHaveAttribute('type', 'password')
      expect(contrasena).toHaveAttribute('autocomplete', 'new-password')
      expect(contrasena).toHaveAttribute('maxlength', '64')
      expect(contrasena).toHaveAccessibleDescription('Entre 8 y 64 caracteres')
      expect(screen.getByRole('button', { name: 'Comenzar' })).toBeInTheDocument()
      expect(screen.getByRole('button', { name: 'Ya tengo cuenta' })).toHaveAttribute('type', 'button')
    })

    it('con una contrasena de 7 caracteres el boton esta deshabilitado y con 8 se habilita', async () => {
      const { usuario } = montar()
      await usuario.type(screen.getByLabelText('Tu apodo'), 'Ana')

      await usuario.type(screen.getByLabelText('Tu contraseña'), '1234567')
      expect(screen.getByRole('button', { name: 'Comenzar' })).toBeDisabled()

      await usuario.type(screen.getByLabelText('Tu contraseña'), '8')
      expect(screen.getByRole('button', { name: 'Comenzar' })).toBeEnabled()
    })

    it('sin apodo no se puede enviar', async () => {
      const { usuario } = montar()

      await usuario.type(screen.getByLabelText('Tu apodo'), '   ')
      await usuario.type(screen.getByLabelText('Tu contraseña'), 'secreta123')

      expect(screen.getByRole('button', { name: 'Comenzar' })).toBeDisabled()
    })

    it('envia el apodo sin espacios de los costados y la contrasena tal cual', async () => {
      const { onCrear, onEntrar, usuario } = montar()

      await usuario.type(screen.getByLabelText('Tu apodo'), '  Ana ')
      await usuario.type(screen.getByLabelText('Tu contraseña'), ' secreta123 ')
      await usuario.click(screen.getByRole('button', { name: 'Comenzar' }))

      expect(onCrear).toHaveBeenCalledWith('Ana', ' secreta123 ')
      expect(onEntrar).not.toHaveBeenCalled()
    })

    it('mientras se envia el boton esta deshabilitado', async () => {
      const { usuario } = montar({ enviando: true })

      await usuario.type(screen.getByLabelText('Tu apodo'), 'Ana')
      await usuario.type(screen.getByLabelText('Tu contraseña'), 'secreta123')

      expect(screen.getByRole('button', { name: 'Comenzar' })).toBeDisabled()
    })
  })

  describe('modo ya tengo cuenta', () => {
    it('cambia el boton, los autocompletados y la ayuda, y permite volver', async () => {
      const { usuario } = montar()

      await usuario.click(screen.getByRole('button', { name: 'Ya tengo cuenta' }))

      expect(screen.getByRole('button', { name: 'Entrar' })).toBeInTheDocument()
      expect(screen.queryByRole('button', { name: 'Comenzar' })).not.toBeInTheDocument()
      expect(screen.getByLabelText('Tu apodo')).toHaveAttribute('autocomplete', 'username')
      expect(screen.getByLabelText('Tu contraseña')).toHaveAttribute('autocomplete', 'current-password')
      expect(screen.queryByText('Entre 8 y 64 caracteres')).not.toBeInTheDocument()

      await usuario.click(screen.getByRole('button', { name: 'Quiero crear una cuenta' }))

      expect(screen.getByRole('button', { name: 'Comenzar' })).toBeInTheDocument()
    })

    it('alcanza con una contrasena no vacia y entra con lo escrito', async () => {
      const { onCrear, onEntrar, usuario } = montar()
      await usuario.click(screen.getByRole('button', { name: 'Ya tengo cuenta' }))
      await usuario.type(screen.getByLabelText('Tu apodo'), 'Ana')
      expect(screen.getByRole('button', { name: 'Entrar' })).toBeDisabled()

      await usuario.type(screen.getByLabelText('Tu contraseña'), 'corta')
      await usuario.click(screen.getByRole('button', { name: 'Entrar' }))

      expect(onEntrar).toHaveBeenCalledWith('Ana', 'corta')
      expect(onCrear).not.toHaveBeenCalled()
    })

    it('al alternar se conserva lo escrito', async () => {
      const { usuario } = montar()
      await usuario.type(screen.getByLabelText('Tu apodo'), 'Ana')
      await usuario.type(screen.getByLabelText('Tu contraseña'), 'secreta123')

      await usuario.click(screen.getByRole('button', { name: 'Ya tengo cuenta' }))

      expect(screen.getByLabelText('Tu apodo')).toHaveValue('Ana')
      expect(screen.getByLabelText('Tu contraseña')).toHaveValue('secreta123')
    })
  })

  describe('errores y avisos', () => {
    it('el error del servidor se anuncia con role alert y describe a los dos campos', () => {
      montar({ error: 'Ese apodo ya está en uso. Probá con otro.' })

      expect(screen.getByRole('alert')).toHaveTextContent('Ese apodo ya está en uso. Probá con otro.')
      expect(screen.getByLabelText('Tu apodo')).toHaveAccessibleDescription('Ese apodo ya está en uso. Probá con otro.')
      expect(screen.getByLabelText('Tu apodo')).toBeInvalid()
      expect(screen.getByLabelText('Tu contraseña')).toHaveAccessibleDescription(
        'Entre 8 y 64 caracteres Ese apodo ya está en uso. Probá con otro.',
      )
    })

    it('cambiar de modo borra el error mostrado', async () => {
      const { usuario } = montar({ error: 'Apodo o contraseña incorrectos' })

      await usuario.click(screen.getByRole('button', { name: 'Ya tengo cuenta' }))

      expect(screen.queryByRole('alert')).not.toBeInTheDocument()
      expect(screen.getByLabelText('Tu apodo')).not.toBeInvalid()
    })

    it('con un aviso abre en modo entrar: quien vuelve porque su sesion termino ya tiene cuenta', () => {
      montar({ aviso: 'Tu sesión terminó. Volvé a entrar.' })

      expect(screen.getByRole('button', { name: 'Entrar' })).toHaveAttribute('type', 'submit')
      expect(screen.queryByRole('button', { name: 'Comenzar' })).not.toBeInTheDocument()
      expect(screen.getByLabelText('Tu contraseña')).toHaveAttribute('autocomplete', 'current-password')
      expect(screen.getByRole('button', { name: 'Quiero crear una cuenta' })).toBeInTheDocument()
    })

    it('sin aviso abre en modo crear', () => {
      montar()

      expect(screen.getByRole('button', { name: 'Comenzar' })).toHaveAttribute('type', 'submit')
      expect(screen.getByLabelText('Tu contraseña')).toHaveAttribute('autocomplete', 'new-password')
    })

    it('el aviso se muestra con role status', () => {
      montar({ aviso: 'Tu sesión terminó. Volvé a entrar.' })

      expect(screen.getByRole('status')).toHaveTextContent('Tu sesión terminó. Volvé a entrar.')
      expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    })

    it('sin aviso ni error no hay anuncios', () => {
      montar()

      expect(screen.queryByRole('status')).not.toBeInTheDocument()
      expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    })
  })
})
