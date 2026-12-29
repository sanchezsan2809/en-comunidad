import { describe, expect, it, vi } from 'vitest'
import { crearConsulta, enviar, ErrorDeApi, fueCancelada, pedir } from './cliente'

function simularFetch(respuesta: Response) {
  const fetch = vi.fn(() => Promise.resolve(respuesta))
  vi.stubGlobal('fetch', fetch)
  return fetch
}

async function errorDe(consulta: Promise<unknown>): Promise<unknown> {
  return consulta.then(
    () => expect.fail('Se esperaba un error'),
    (error: unknown) => error,
  )
}

describe('pedir', () => {
  it('completa la ruta y los parámetros, y omite los que no tienen valor', async () => {
    const fetch = simularFetch(Response.json({}))
    await pedir('/api/v1/instituciones/{id}/red', {
      ruta: { id: 'a/b' },
      consulta: { alcance: 'radio', tipo: 'Comedores y merenderos', recursero: undefined },
    })
    expect(fetch).toHaveBeenCalledWith(
      '/api/v1/instituciones/a%2Fb/red?alcance=radio&tipo=Comedores+y+merenderos',
      expect.anything(),
    )
  })

  it('convierte un ProblemDetail en un error con su código y su mensaje', async () => {
    simularFetch(
      Response.json({ status: 404, codigo: 'institucion-inexistente', detail: 'No hay ninguna.' }, { status: 404 }),
    )
    const error = await errorDe(pedir('/api/v1/instituciones/{id}', { ruta: { id: '999' } }))
    expect(error).toBeInstanceOf(ErrorDeApi)
    expect(error).toMatchObject({ codigo: 'institucion-inexistente', message: 'No hay ninguna.' })
  })

  it.each([
    ['un error que no escribió la API', new Response('Bad Gateway', { status: 502 })],
    ['una respuesta que no es JSON', new Response('<!doctype html>')],
  ])('trata %s como falta de conexión', async (_caso, respuesta) => {
    simularFetch(respuesta)
    expect(await errorDe(pedir('/api/v1/catalogos'))).toMatchObject({ codigo: 'sin-conexion' })
  })

  it('trata la falta de red como falta de conexión', async () => {
    vi.stubGlobal('fetch', () => Promise.reject(new TypeError('Failed to fetch')))
    expect(await errorDe(pedir('/api/v1/catalogos'))).toMatchObject({ codigo: 'sin-conexion' })
  })
})

describe('crearConsulta', () => {
  it('cancela la consulta anterior cuando llega otra', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(
        (url: string, { signal }: { signal: AbortSignal }) =>
          new Promise((resolver, rechazar) => {
            signal.addEventListener('abort', () => {
              rechazar(signal.reason as Error)
            })
            if (url.includes('nueva')) {
              resolver(Response.json({ total: 0, instituciones: [] }))
            }
          }),
      ),
    )
    const consultar = crearConsulta()
    const vieja = errorDe(consultar('/api/v1/instituciones', { consulta: { q: 'vieja' } }))
    const nueva = consultar('/api/v1/instituciones', { consulta: { q: 'nueva' } })
    expect(fueCancelada(await vieja)).toBe(true)
    await expect(nueva).resolves.toEqual({ total: 0, instituciones: [] })
  })
})

describe('enviar', () => {
  const rechazo = (codigo: string) => Response.json({ codigo, detail: 'No.' }, { status: 403 })
  const simular = (...respuestas: Response[]) => {
    document.cookie = 'XSRF-TOKEN=vigente'
    const fetch = vi.fn<(url: string, pedido?: RequestInit) => Promise<Response>>(() => Promise.resolve(respuestas.shift() ?? Response.error()))
    vi.stubGlobal('fetch', fetch)
    return () => fetch.mock.calls.map(([url, pedido]) => `${pedido?.method ?? 'GET'} ${url}`)
  }

  it('repite el token de la cookie en la cabecera', async () => {
    document.cookie = 'XSRF-TOKEN=vigente'
    const fetch = simularFetch(new Response(null, { status: 204 }))
    await enviar('delete', '/api/v1/sesion', undefined)
    expect(fetch).toHaveBeenCalledWith(
      '/api/v1/sesion',
      expect.objectContaining({ method: 'DELETE', headers: expect.objectContaining({ 'X-XSRF-TOKEN': 'vigente' }) as object }),
    )
  })

  it('si el token ya no sirve, pide otro y prueba una sola vez más', async () => {
    const pedidos = simular(rechazo('csrf-invalido'), Response.json({ usuario: null }), rechazo('csrf-invalido'))
    expect(await errorDe(enviar('delete', '/api/v1/sesion', undefined))).toMatchObject({ codigo: 'csrf-invalido' })
    expect(pedidos()).toEqual(['DELETE /api/v1/sesion', 'GET /api/v1/sesion', 'DELETE /api/v1/sesion'])
  })

  it('no repite un pedido rechazado por otro motivo', async () => {
    const pedidos = simular(rechazo('sin-permiso'))
    expect(await errorDe(enviar('delete', '/api/v1/sesion', undefined))).toMatchObject({ codigo: 'sin-permiso' })
    expect(pedidos()).toHaveLength(1)
  })
})
