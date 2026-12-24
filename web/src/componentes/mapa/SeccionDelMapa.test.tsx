import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Map as MapaDeLeaflet } from 'leaflet'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { App } from '../../App'
import { institucion, simularApi, TREBOL } from '../../api-simulada'
import { iconoDe } from './icono'
import type { Ubicada } from './puntos'

// jsdom no carga imágenes, así que ninguna prueba le pide mosaicos a OpenStreetMap.

function abrir(url = '/') {
  window.history.replaceState(null, '', url)
  simularApi()
  render(<App />)
  return userEvent.setup()
}

const mapa = () => screen.getByRole('region', { name: 'Mapa de localidades y efectores' })
const marcadores = () => [...mapa().querySelectorAll<HTMLElement>('.sector-marker')]
const contornos = () => [...mapa().querySelectorAll('path.leaflet-interactive')]
const esperarMarcadores = (cantidad: number) =>
  waitFor(() => {
    expect(marcadores()).toHaveLength(cantidad)
  })

beforeEach(() => {
  // Sin animaciones: Leaflet las termina con un temporizador que puede sobrevivir al desmontaje de cada prueba.
  window.matchMedia = (consulta) => ({ matches: consulta.includes('reduced-motion'), media: consulta }) as MediaQueryList
  // Leaflet necesita un tamaño para calcular posiciones y pedir mosaicos.
  vi.spyOn(HTMLElement.prototype, 'clientWidth', 'get').mockReturnValue(800)
  vi.spyOn(HTMLElement.prototype, 'clientHeight', 'get').mockReturnValue(600)
})

describe('Mapa', () => {
  it('muestra lo mismo que el listado, salvo las sedes sin coordenadas', async () => {
    abrir()
    await esperarMarcadores(3)
    expect(await screen.findByRole('button', { name: /Merendero/ })).toBeInTheDocument()
  })

  it('con una red distingue el punto de partida y los referentes', async () => {
    abrir('/?origen=6&alcance=radio')
    // Origen, Trébol y las dos sedes de Cultura.
    await esperarMarcadores(4)
    expect(mapa().querySelectorAll('.sector-marker [stroke="#122f32"]')).toHaveLength(1)
    expect(mapa().querySelectorAll('.sector-marker [stroke-dasharray]')).toHaveLength(2)
    expect(mapa()).toHaveTextContent('Radio de 5 km + referentes de articulación')
    expect(mapa().querySelector('path[stroke="#256f8c"]')).toBeInTheDocument()
  })

  it('tocar un marcador abre la misma ficha que la tarjeta, sin mover el encuadre', async () => {
    const encuadrar = vi.spyOn(MapaDeLeaflet.prototype, 'fitBounds')
    const usuario = abrir('/?origen=6')
    await esperarMarcadores(4)
    await waitFor(() => {
      expect(contornos()).toHaveLength(2)
    })
    encuadrar.mockClear()

    const trebol = marcadores().find((m) => m.querySelector('[fill-opacity]'))
    fireEvent.click(trebol as HTMLElement)
    const ficha = await screen.findByRole('region', { name: 'Ficha del efector' })
    expect(ficha).toHaveTextContent(TREBOL.nombre)
    expect(within(mapa()).getByText(TREBOL.nombre)).toBeInTheDocument()

    await usuario.click(within(ficha).getByRole('button', { name: 'Cerrar ficha' }))
    expect(within(mapa()).queryByText(TREBOL.nombre)).not.toBeInTheDocument()
    expect(encuadrar).not.toHaveBeenCalled()

    await usuario.click(screen.getByLabelText('Ampliar a 5 km'))
    await waitFor(() => {
      expect(encuadrar).toHaveBeenCalled()
    })
  })

  it('tocar una localidad la elige y la resalta', async () => {
    abrir()
    await waitFor(() => {
      expect(contornos()).toHaveLength(2)
    })
    fireEvent.click(contornos()[1] as Element)
    expect(window.location.search).toBe('?localidad=Sur')
    await waitFor(() => {
      expect(contornos().map((c) => c.getAttribute('stroke-width'))).toEqual(['1.2', '2.6'])
    })
    expect(mapa()).toHaveTextContent('Sur + referentes de articulación')
  })

  it('la leyenda empieza cerrada y lista solo los tipos que se ven', async () => {
    abrir()
    await esperarMarcadores(3)
    const leyenda = mapa().querySelector('details')
    expect(leyenda).not.toHaveAttribute('open')
    const tipos = [...mapa().querySelectorAll('.type-legend-items > div')].map((d) => d.textContent)
    expect(tipos).toEqual(['Clubes de barrio', 'Educación secundaria - común - Estatal', 'Salud'])
  })

  it('si faltan los mosaicos avisa, y el aviso se va cuando vuelven', async () => {
    abrir()
    await esperarMarcadores(3)
    await waitFor(() => {
      expect(contornos()).toHaveLength(2)
    })
    const mosaicos = [...mapa().querySelectorAll('img.leaflet-tile')]
    expect(mosaicos.length).toBeGreaterThan(6)
    expect(mosaicos[0]).toHaveAttribute('src', expect.stringMatching(/^https:\/\/tile\.openstreetmap\.org\/\d+\//))
    mosaicos.slice(0, 6).forEach((m) => fireEvent.error(m))
    expect(await screen.findByRole('alert')).toHaveTextContent('No se pudo cargar el fondo cartográfico')
    expect(marcadores()).toHaveLength(3)
    fireEvent.load(mosaicos[6] as Element)
    await waitFor(() => {
      expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    })
  })
})

describe('Icono', () => {
  it.each([
    ['ESTATAL', 'polygon points="14,3'],
    ['COMUNITARIA', 'rect'],
    ['PRIVADA', 'circle'],
    [null, 'polygon points="14,2'],
  ] as const)('la gestión %s se dibuja con <%s', (gestion, forma) => {
    const marca = { institucion: institucion({ gestion, tipo: 'Tipo nuevo' }) as Ubicada, esOrigen: false, esReferente: false }
    const { html } = iconoDe(marca).options
    expect(html).toContain(`<${forma}`)
    expect(html).toContain('fill="#596675"')
  })
})
