import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import axe from 'axe-core'
import { describe, expect, it, vi } from 'vitest'
import { CEIBOS, simularApi, usuario } from './api-simulada'
import { App } from './App'

function abrir(url = '/') {
  window.history.replaceState(null, '', url)
  const pedidas = simularApi({ sesion: usuario(), usuarios: [], enviados: [] })
  const { container } = render(<App />)
  return { pedidas, container, teclado: userEvent.setup() }
}

const seccion = async () => within(await screen.findByRole('region', { name: 'Qué falta relevar' }))
const relevadas = (pedidas: string[]) => pedidas.filter((p) => p.includes('relevamiento'))
const renglon = (s: Awaited<ReturnType<typeof seccion>>, funcion: string) =>
  s.getByText(funcion, { selector: 'strong' }).closest('li')

describe('Qué falta relevar', () => {
  it('se pide recién al abrirla y aclara qué significa un cero', async () => {
    const { pedidas, container, teclado } = abrir()
    const s = await seccion()
    expect(relevadas(pedidas)).toEqual([])
    await teclado.click(s.getByText('Qué falta relevar'))
    expect(await s.findByText('4 fichas · 1 con coordenadas pendientes')).toBeInTheDocument()
    expect(relevadas(pedidas)).toEqual(['/api/v1/relevamiento'])
    expect(s.getByText(/no que el servicio no exista/)).toBeInTheDocument()
    expect(s.getByText(/puede contar en varias temáticas/)).toBeInTheDocument()
    expect(s.getByText(/^Alimentación y apoyo material/)).toHaveTextContent('Alimentación y apoyo material: 0')
    const { violations } = await axe.run(container, { rules: { 'color-contrast': { enabled: false } } })
    expect(violations.map((v) => v.id)).toEqual([])
  })

  it('en todo Pilar junta las localidades que están igual', async () => {
    const { teclado } = abrir()
    const s = await seccion()
    await teclado.click(s.getByText('Qué falta relevar'))
    await s.findByText('Mediación')
    expect(renglon(s, 'Cultura')).toHaveTextContent(
      'CulturaTerritorio sin informar En todas las localidadesCasa de Cultura Norte (ficticia) · Territorio sin informar',
    )
    expect(renglon(s, 'Mediación')).toHaveTextContent(/^Mediación · para todo el partidoFalta cargar$/)
    expect(renglon(s, 'Servicio Local')).toHaveTextContent(
      'Cubierta NorteFalta cargar Sur. Mientras tanto, se recurre a Servicio Zonal.Club El Trébol (ficticio) · Norte',
    )
  })

  it('parte de la localidad de la búsqueda, y proponer la lleva al formulario', async () => {
    const { pedidas, teclado } = abrir(`/?origen=${CEIBOS.id}`)
    await screen.findByRole('region', { name: 'Otros efectores' })
    const s = await seccion()
    await teclado.click(s.getByText('Qué falta relevar'))
    await s.findByText('Mediación')
    expect(relevadas(pedidas)).toEqual(['/api/v1/relevamiento?localidad=Norte'])
    await teclado.selectOptions(s.getByLabelText('Revisar una localidad'), 'Sur')
    await waitFor(() => {
      expect(renglon(s, 'Servicio Local')).toHaveTextContent(/Falta cargar\. Mientras tanto, se recurre a Servicio Zonal\.$/)
    })
    await teclado.click(s.getByRole('button', { name: 'Proponer una institución' }))
    const d = within(await screen.findByRole('dialog', { name: 'Proponer una institución' }))
    expect(d.getByLabelText('Localidad')).toHaveValue('Sur')
  })

  it('si falla, lo dice y se puede reintentar', async () => {
    const { teclado } = abrir()
    const s = await seccion()
    const normal = globalThis.fetch
    vi.stubGlobal('fetch', () => Promise.reject(new TypeError('sin red')))
    await teclado.click(s.getByText('Qué falta relevar'))
    expect(await s.findByRole('alert')).toHaveTextContent('No pudimos conectarnos')
    vi.stubGlobal('fetch', normal)
    await teclado.click(s.getByRole('button', { name: 'Reintentar' }))
    expect(await s.findByText('Mediación')).toBeInTheDocument()
  })
})
