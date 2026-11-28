import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it } from 'vitest'
import { olvidarPreferenciaDeSonido } from '../sonido/preferencia'
import { SonidoProvider } from '../sonido/SonidoContexto'
import { motorEspia } from '../test/motorEspia'
import { BotonDeSonido } from './BotonDeSonido'

function montar(motor = motorEspia()) {
  render(
    <SonidoProvider motor={motor}>
      <button type="button">Antes</button>
      <BotonDeSonido />
    </SonidoProvider>,
  )
  return motor
}

describe('BotonDeSonido', () => {
  beforeEach(() => {
    olvidarPreferenciaDeSonido()
  })

  it('su_nombre_dice_la_accion_y_aria_pressed_el_estado_y_los_dos_cambian_al_tocarlo', async () => {
    const usuario = userEvent.setup()
    const motor = montar()
    const boton = screen.getByRole('button', { name: 'Silenciar el sonido' })
    expect(boton).toHaveAttribute('aria-pressed', 'false')

    await usuario.click(boton)

    expect(boton).toHaveAccessibleName('Activar el sonido')
    expect(boton).toHaveAttribute('aria-pressed', 'true')
    expect(motor.silenciar).toHaveBeenLastCalledWith(true)

    await usuario.click(boton)

    expect(boton).toHaveAccessibleName('Silenciar el sonido')
    expect(boton).toHaveAttribute('aria-pressed', 'false')
    expect(motor.silenciar).toHaveBeenLastCalledWith(false)
  })

  it('se_alcanza_y_se_activa_con_el_teclado_con_enter_y_con_espacio', async () => {
    const usuario = userEvent.setup()
    montar()

    await usuario.tab()
    await usuario.tab()
    const boton = screen.getByRole('button', { name: 'Silenciar el sonido' })
    expect(boton).toHaveFocus()
    await usuario.keyboard('{Enter}')
    expect(boton).toHaveAttribute('aria-pressed', 'true')
    await usuario.keyboard(' ')
    expect(boton).toHaveAttribute('aria-pressed', 'false')
  })

  it('es_un_boton_de_verdad_con_el_nombre_en_texto_y_el_icono_decorativo', () => {
    montar()

    const boton = screen.getByRole('button', { name: 'Silenciar el sonido' })
    expect(boton.tagName).toBe('BUTTON')
    expect(boton).toHaveAttribute('type', 'button')
    expect(boton).toHaveTextContent('Silenciar el sonido')
    const icono = boton.querySelector('svg')!
    expect(icono).toHaveAttribute('aria-hidden', 'true')
    expect(icono).toHaveAttribute('focusable', 'false')
  })

  it('el_icono_cambia_de_forma_no_solo_de_color', async () => {
    const usuario = userEvent.setup()
    montar()
    const boton = screen.getByRole('button', { name: 'Silenciar el sonido' })
    expect(boton.querySelector('[data-icono="ondas"]')).toBeInTheDocument()
    expect(boton.querySelector('[data-icono="tachado"]')).not.toBeInTheDocument()

    await usuario.click(boton)

    expect(boton.querySelector('[data-icono="ondas"]')).not.toBeInTheDocument()
    expect(boton.querySelector('[data-icono="tachado"]')).toBeInTheDocument()
  })

  it('sin_sonido_disponible_no_se_dibuja', () => {
    montar(motorEspia(false))

    expect(screen.queryByRole('button', { name: /sonido/ })).not.toBeInTheDocument()
  })
})
