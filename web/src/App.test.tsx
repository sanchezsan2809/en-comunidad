import { act, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import axe from 'axe-core'
import { describe, expect, it, vi } from 'vitest'
import { simularApi } from './api-simulada'
import { App } from './App'

function abrir(url = '/') {
  window.history.replaceState(null, '', url)
  const pedidas = simularApi()
  const { container } = render(<App />)
  return { pedidas, container, usuario: userEvent.setup() }
}

const buscador = () => screen.getByRole('combobox', { name: 'Institución de partida' })
const sugerencias = async () => within(await screen.findByRole('listbox')).getAllByRole('option')
const referentes = () => screen.findByRole('region', { name: 'Referentes de articulación' })
const efectores = () => screen.findByRole('region', { name: 'Otros efectores' })
const nombres = (seccion: HTMLElement) =>
  [...seccion.querySelectorAll('.result strong')].map((e) => e.textContent)

function comprobarEmergencias() {
  for (const numero of ['107', '100', '911', '103']) {
    expect(screen.getByRole('link', { name: new RegExp(`^${numero}`) })).toHaveAttribute('href', `tel:${numero}`)
  }
}

async function sinFaltasDeAccesibilidad(container: HTMLElement) {
  // jsdom no pinta la página: el contraste se comprueba en un navegador real.
  const { violations } = await axe.run(container, { rules: { 'color-contrast': { enabled: false } } })
  expect(violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.html).join(' ')}`)).toEqual([])
}

describe('Primera pantalla', () => {
  it('muestra todas las instituciones, sin red esencial', async () => {
    const { container } = abrir()
    const listado = await screen.findByRole('region', { name: 'Instituciones' })
    expect(nombres(listado)).toHaveLength(4)
    expect(screen.queryByRole('region', { name: 'Referentes de articulación' })).not.toBeInTheDocument()
    expect(screen.getByText('4 instituciones')).toHaveAttribute('role', 'status')
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Una institución. Su red cercana.')
    comprobarEmergencias()
    await sinFaltasDeAccesibilidad(container)
  })

  it('muestra las emergencias antes de que la API responda', () => {
    vi.stubGlobal('fetch', () => new Promise(() => undefined))
    render(<App />)
    expect(screen.getByText('Cargando instituciones…')).toBeInTheDocument()
    comprobarEmergencias()
  })

  it('con la API apagada muestra un solo aviso, mantiene las emergencias y permite reintentar', async () => {
    vi.stubGlobal('fetch', () => Promise.reject(new TypeError('Failed to fetch')))
    const { container } = render(<App />)
    expect(await screen.findByRole('alert')).toHaveTextContent('No pudimos conectarnos con el directorio')
    comprobarEmergencias()
    await sinFaltasDeAccesibilidad(container)

    simularApi()
    await userEvent.click(screen.getByRole('button', { name: 'Volver a intentar' }))
    await screen.findByRole('region', { name: 'Instituciones' })
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })
})

describe('Buscador', () => {
  it('se maneja con el teclado y sigue el patrón combobox', async () => {
    const { usuario, container } = abrir()
    await usuario.type(buscador(), 'ficticia')
    const opciones = await sugerencias()
    expect(opciones).toHaveLength(2)
    expect(buscador()).toHaveAttribute('aria-expanded', 'true')
    await sinFaltasDeAccesibilidad(container)

    await usuario.keyboard('{ArrowDown}{ArrowDown}')
    expect(opciones[1]).toHaveAttribute('aria-selected', 'true')
    expect(buscador()).toHaveAttribute('aria-activedescendant', opciones[1]?.id)
    await usuario.keyboard('{ArrowDown}')
    expect(opciones[0]).toHaveAttribute('aria-selected', 'true')

    await usuario.keyboard('{Escape}')
    expect(screen.queryByRole('listbox')).not.toBeInTheDocument()
    expect(buscador()).toHaveValue('ficticia')

    await usuario.keyboard('{ArrowDown}')
    await sugerencias()
    await usuario.keyboard('{Enter}')
    const partida = await screen.findByRole('group', { name: 'Punto de partida' })
    expect(partida).toHaveTextContent('Escuela Los Ceibos (ficticia)')
    expect(partida).toHaveFocus()
    expect(buscador()).toHaveValue('Escuela Los Ceibos (ficticia)')
    expect(window.location.search).toBe('?origen=6')
  })

  it('espera entre teclas y no busca con menos de dos caracteres', async () => {
    const { usuario, pedidas } = abrir()
    await usuario.type(buscador(), 'c')
    await usuario.type(buscador(), 'eibos')
    expect(await sugerencias()).toHaveLength(1)
    expect(pedidas.filter((p) => p.includes('q='))).toEqual(['/api/v1/instituciones?q=ceibos'])
  })

  it('avisa si no hay coincidencias', async () => {
    const { usuario } = abrir()
    await usuario.type(buscador(), 'zzz')
    expect(await screen.findByText('Sin coincidencias. Probá otra parte del nombre.')).toBeInTheDocument()
  })
})

describe('Red de una institución', () => {
  it('muestra referentes y efectores con las distancias de la API', async () => {
    const { container } = abrir('/?origen=6')
    const red = await referentes()
    expect(within(red).getByRole('button', { name: /Cultura Norte/ })).toHaveTextContent(
      /0,7 km.*Sede más cercana de este servicio/,
    )
    expect(red).toHaveTextContent('Otras sedes del mismo servicio')
    const otros = await efectores()
    expect(within(otros).getByRole('button', { name: /Trébol/ })).toHaveTextContent('≈ 0,8 km')
    expect(within(otros).getByRole('button', { name: /Merendero/ })).toHaveTextContent(
      /Ubicación pendiente.*Dirección pendiente.*sede por confirmar/,
    )
    expect(screen.getByText('2 referentes de articulación y 2 otros efectores')).toHaveAttribute('role', 'status')
    await sinFaltasDeAccesibilidad(container)
  })

  it('los filtros cambian los efectores, nunca la red esencial (RF-07)', async () => {
    const { usuario } = abrir('/?origen=6')
    const antes = nombres(await referentes())
    await usuario.selectOptions(screen.getByLabelText('¿Qué necesitás articular?'), 'Salud')
    expect(await screen.findByText(/No hay otros efectores cargados/)).toBeInTheDocument()
    expect(nombres(await referentes())).toEqual(antes)
  })

  it('el estado del punto se filtra en la web, sin tocar la red esencial', async () => {
    const { usuario, pedidas } = abrir('/?origen=6')
    const antes = nombres(await referentes())
    await usuario.selectOptions(screen.getByLabelText('Estado del punto'), 'Coordenadas pendientes')
    await vi.waitFor(async () => {
      expect(nombres(await efectores())).toEqual(['Merendero Solcito (ficticio)'])
    })
    expect(nombres(await referentes())).toEqual(antes)
    expect(pedidas.some((p) => p.includes('/red') && p.includes('conPunto'))).toBe(false)
    expect(screen.getByText('Más filtros · 1 activo')).toBeInTheDocument()
  })

  it('con 5 km consulta el radio y deshabilita la localidad', async () => {
    const { usuario, pedidas } = abrir('/?origen=6')
    await referentes()
    await usuario.click(screen.getByLabelText('Ampliar a 5 km'))
    expect(await screen.findByText('Hasta 5 km · distancia en línea recta')).toBeInTheDocument()
    expect(nombres(await efectores())).toEqual(['Club El Trébol (ficticio)'])
    expect(within(await referentes()).getByRole('button', { name: /Cultura Sur/, hidden: true })).toHaveTextContent(
      'Otra localidad · fuera de 5 km · se mantiene por articulación',
    )
    expect(screen.getByLabelText('Localidad')).toBeDisabled()
    expect(pedidas.at(-1)).toBe('/api/v1/instituciones/6/red?alcance=radio')
  })

  it('sin coordenadas no permite los 5 km, lo explica y no inventa la sede más cercana', async () => {
    abrir('/?origen=8')
    const red = await referentes()
    expect(screen.getByLabelText('Ampliar a 5 km')).toBeDisabled()
    expect(screen.getByLabelText('Ampliar a 5 km')).toHaveAccessibleDescription(/requieren confirmar la sede/)
    expect(red).toHaveTextContent('Servicio de articulación')
    expect(within(red).queryByText('Sede más cercana de este servicio')).not.toBeInTheDocument()
  })

  it('elegir una sede sin coordenadas con 5 km vuelve a su localidad', async () => {
    const { usuario } = abrir('/?alcance=radio')
    await usuario.click(await screen.findByRole('button', { name: /Merendero/ }))
    await referentes()
    expect(window.location.search).toBe('?origen=8')
  })
})

describe('Red de un territorio', () => {
  it.each(['/?localidad=Norte', '/?recursero=delviso'])('%s muestra la red esencial, sin distancias', async (url) => {
    abrir(url)
    const red = await referentes()
    expect(nombres(red)).toHaveLength(2)
    expect(red.querySelector('.distance')).toBeNull()
  })

  it('elegir otra localidad deja de usar la institución de partida', async () => {
    const { usuario } = abrir('/?origen=6')
    await referentes()
    await usuario.selectOptions(screen.getByLabelText('Localidad'), 'Sur')
    expect(window.location.search).toBe('?localidad=Sur')
    await vi.waitFor(() => {
      expect(screen.queryByRole('group', { name: 'Punto de partida' })).not.toBeInTheDocument()
    })
  })
})

describe('Ficha', () => {
  it('dice qué datos faltan y no deduce la gestión', async () => {
    const { usuario, container } = abrir('/?origen=6')
    await usuario.click(within(await efectores()).getByRole('button', { name: /Merendero/ }))
    const ficha = screen.getByRole('region', { name: 'Ficha del efector' })
    expect(ficha).toHaveFocus()
    expect(ficha).toHaveTextContent('Dirección pendiente')
    expect(ficha).toHaveTextContent('Gestión: Por confirmar')
    expect(ficha).toHaveTextContent('Temáticas para explorar: Alimentación y apoyo material')
    expect(ficha).toHaveTextContent('Estado del punto: Coordenadas pendientes')
    expect(within(ficha).queryByRole('link')).not.toBeInTheDocument()
    await sinFaltasDeAccesibilidad(container)

    await usuario.click(within(ficha).getByRole('button', { name: 'Cerrar ficha' }))
    expect(within(await efectores()).getByRole('button', { name: /Merendero/ })).toHaveFocus()
  })

  it('enlaza al mapa, muestra los alias y permite usarla como punto de partida', async () => {
    const { usuario } = abrir('/?origen=6')
    await usuario.click(await screen.findByRole('button', { name: 'Ver ficha' }))
    const ficha = screen.getByRole('region', { name: 'Ficha del efector' })
    expect(ficha).toHaveTextContent('También conocida como: Secundaria del Ceibal (ficticia)')
    expect(within(ficha).getByRole('link')).toHaveAttribute(
      'href',
      'https://www.google.com/maps/search/?api=1&query=-34.4%2C-58.8',
    )
    expect(within(ficha).queryByRole('button', { name: 'Usar como punto de partida' })).not.toBeInTheDocument()

    await usuario.click(within(await efectores()).getByRole('button', { name: /Trébol/ }))
    await usuario.click(screen.getByRole('button', { name: 'Usar como punto de partida' }))
    expect(window.location.search).toBe('?origen=7')
    await vi.waitFor(() => {
      expect(screen.queryByRole('region', { name: 'Ficha del efector' })).not.toBeInTheDocument()
    })
  })
})

describe('URL', () => {
  it('se puede volver atrás', async () => {
    const { usuario } = abrir('/?origen=6')
    await referentes()
    await usuario.click(screen.getByLabelText('Ampliar a 5 km'))
    await screen.findByText('Hasta 5 km · distancia en línea recta')
    await act(async () => {
      window.history.back()
      await new Promise((listo) => {
        window.addEventListener('popstate', listo, { once: true })
      })
    })
    expect(window.location.search).toBe('?origen=6')
    expect(await screen.findByText('Misma localidad · sedes sin punto al final')).toBeInTheDocument()
    expect(screen.getByLabelText('Misma localidad')).toBeChecked()
  })

  it.each([
    ['/?origen=999', 'La institución de este enlace no está en el directorio.'],
    ['/?necesidad=INVENTADA', 'Este enlace tiene un filtro que no existe'],
    ['/?alcance=lejos', 'Este enlace tiene un filtro que no existe'],
    ['/?origen=6&conPunto=quizas', 'Este enlace tiene un filtro que no existe'],
  ])('%s muestra un mensaje y permite empezar de nuevo', async (url, mensaje) => {
    const { usuario, container } = abrir(url)
    expect(await screen.findByRole('alert')).toHaveTextContent(mensaje)
    await sinFaltasDeAccesibilidad(container)
    await usuario.click(screen.getByRole('button', { name: 'Empezar de nuevo' }))
    expect(nombres(await screen.findByRole('region', { name: 'Instituciones' }))).toHaveLength(4)
    expect(window.location.search).toBe('')
  })

  it('un enlace a 5 km desde una sede sin coordenadas ofrece ver su localidad', async () => {
    const { usuario } = abrir('/?origen=8&alcance=radio')
    await usuario.click(await screen.findByRole('button', { name: 'Ver su localidad' }))
    await referentes()
    expect(window.location.search).toBe('?origen=8')
  })

  it('«Ver todo Pilar» limpia todo, también el texto del buscador', async () => {
    const { usuario } = abrir('/?localidad=Norte&necesidad=SALUD&conPunto=true')
    await referentes()
    await usuario.type(buscador(), 'algo')
    await usuario.click(screen.getByRole('button', { name: 'Ver todo Pilar' }))
    expect(await screen.findByRole('region', { name: 'Instituciones' })).toBeInTheDocument()
    expect(window.location.search).toBe('')
    expect(buscador()).toHaveValue('')
    expect(screen.getByLabelText('¿Qué necesitás articular?')).toHaveValue('')
  })
})
