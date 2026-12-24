import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { App } from './App'

const CATALOGOS = { localidades: ['Norte'], tipos: [], necesidades: [], recurseros: [], serviciosEsenciales: [] }

function comprobarEmergencias() {
  for (const numero of ['107', '100', '911', '103']) {
    expect(screen.getByRole('link', { name: new RegExp(`^${numero}`) })).toHaveAttribute('href', `tel:${numero}`)
  }
}

describe('Primera pantalla', () => {
  it('muestra la presentación y las emergencias, sin avisos si la API responde', async () => {
    const fetch = vi.fn(() => Promise.resolve(Response.json(CATALOGOS)))
    vi.stubGlobal('fetch', fetch)
    render(<App />)
    await vi.waitFor(() => {
      expect(fetch).toHaveBeenCalled()
    })
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Una institución. Su red cercana.')
    comprobarEmergencias()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('muestra las emergencias antes de que la API responda', () => {
    vi.stubGlobal('fetch', () => new Promise(() => undefined))
    render(<App />)
    comprobarEmergencias()
  })

  it('con la API apagada avisa, mantiene las emergencias y permite reintentar', async () => {
    const fetch = vi.fn(() => Promise.reject(new TypeError('Failed to fetch')))
    vi.stubGlobal('fetch', fetch)
    render(<App />)
    expect(await screen.findByRole('alert')).toHaveTextContent('No pudimos conectarnos con el directorio')
    comprobarEmergencias()

    fetch.mockResolvedValue(Response.json(CATALOGOS) as never)
    await userEvent.click(screen.getByRole('button', { name: 'Volver a intentar' }))
    await vi.waitFor(() => {
      expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    })
  })
})
