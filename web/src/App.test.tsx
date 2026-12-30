import { act, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import axe from 'axe-core'
import { describe, expect, it, vi } from 'vitest'
import { CEIBOS, simularApi, TREBOL } from './api-simulada'
import { App } from './App'
import { leerXlsx } from './leer-xlsx'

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

it('si la base deja de responder ofrece reintentar la misma búsqueda, sin culpar al enlace', async () => {
  simularApi()
  const responder = window.fetch.bind(window)
  const problema = { codigo: 'directorio-no-disponible', detail: 'El directorio no está disponible en este momento.' }
  vi.stubGlobal('fetch', (ruta: string) =>
    ruta.includes('/red') ? Promise.resolve(Response.json(problema, { status: 503 })) : responder(ruta),
  )
  window.history.replaceState(null, '', '/?origen=6')
  render(<App />)
  const aviso = await screen.findByRole('alert')
  expect(aviso).toHaveTextContent('El directorio no está disponible en este momento.')
  expect(within(aviso).getByRole('button', { name: 'Volver a intentar' })).toBeInTheDocument()
  comprobarEmergencias()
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
    expect(pedidas).toContain('/api/v1/instituciones/6/red?alcance=radio')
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
    expect(await within(ficha).findByText('Sin contactos publicados')).toBeInTheDocument()
    expect(ficha).toHaveTextContent('Horario sin informar')
    expect(ficha).toHaveTextContent('Sin fuentes informadas')
    expect(ficha).toHaveTextContent('Revisión documental: sin fecha')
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
    expect(within(ficha).getByRole('link', { name: /Google Maps/ })).toHaveAttribute(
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

describe('Datos de la ficha', () => {
  const abrirTrebol = async (usuario: ReturnType<typeof userEvent.setup>) => {
    await usuario.click(within(await efectores()).getByRole('button', { name: /Trébol/ }))
    return screen.getByRole('region', { name: 'Ficha del efector' })
  }
  const grupo = (ficha: HTMLElement, titulo: string) =>
    [...(within(ficha).getByRole('heading', { name: titulo }).parentElement?.querySelectorAll('li') ?? [])].map(
      (e) => e.textContent,
    )

  it('muestra cada dato con su vigencia, su fuente y su fecha, y los descartados al final', async () => {
    const { usuario, container } = abrir('/?origen=6')
    const ficha = await abrirTrebol(usuario)
    expect(await within(ficha).findByText('Contactos y fuentes cargados')).toHaveAttribute('role', 'status')
    expect(ficha).toHaveFocus()
    expect(grupo(ficha, 'Teléfono')).toEqual([
      '0230-400-0002 Confirmado desde el 1/12/2026Fuente: Sitio ficticio ↗ · sin fechaNo funciona',
      '0230-400-0003 Por confirmarFuente sin informarSolo por la mañana.No funciona',
      '0230-400-0001 Descartado · sin fechaFuente: Guía ficticia · 2024',
    ])
    expect(ficha).toHaveTextContent('Revisión documental: 24/11/2026. No confirma los datos')
    await sinFaltasDeAccesibilidad(container)
  })

  it('si las fuentes informan distinto lo avisa y muestra todos los valores (RF-13)', async () => {
    const { usuario } = abrir('/?origen=6')
    const ficha = await abrirTrebol(usuario)
    expect(await within(ficha).findAllByText('Las fuentes informan distinto.')).toHaveLength(2)
    expect(grupo(ficha, 'Horarios')).toHaveLength(2)
    expect(ficha).toHaveTextContent('La dirección principal de la ficha es Calle Ficticia s/n.')
    expect(grupo(ficha, 'Dirección según las fuentes')[0]).toContain('Calle Ficticia 700')
  })

  it('si la consulta falla conserva lo que ya tenía y permite reintentar', async () => {
    const { usuario, container } = abrir('/?origen=6')
    await efectores()
    vi.stubGlobal('fetch', () => Promise.reject(new TypeError('Failed to fetch')))
    const ficha = await abrirTrebol(usuario)
    expect(await within(ficha).findByRole('alert')).toHaveTextContent('No pudimos cargar los contactos')
    expect(ficha).toHaveTextContent('Calle Ficticia s/n')
    await sinFaltasDeAccesibilidad(container)

    simularApi()
    await usuario.click(within(ficha).getByRole('button', { name: 'Volver a intentar' }))
    expect(ficha).toHaveFocus()
    expect(await within(ficha).findByRole('heading', { name: 'Teléfono' })).toBeInTheDocument()
    expect(within(ficha).queryByRole('alert')).not.toBeInTheDocument()
  })

  it('al cambiar de ficha no muestra los datos de la anterior, aunque lleguen tarde', async () => {
    const { usuario } = abrir('/?origen=6')
    await efectores()
    const responder = fetch
    let entregar = () => undefined as unknown
    // Ignora la cancelación, para probar el peor caso.
    vi.stubGlobal('fetch', (ruta: string) =>
      ruta.endsWith('/7')
        ? new Promise((listo) => {
            entregar = () => {
              listo(responder(ruta))
            }
          })
        : responder(ruta),
    )
    const ficha = await abrirTrebol(usuario)
    expect(ficha).toHaveTextContent('Cargando contactos y fuentes…')
    await usuario.click(within(await efectores()).getByRole('button', { name: /Merendero/ }))
    await within(ficha).findByText('Sin contactos publicados')
    await act(async () => {
      entregar()
      await new Promise((listo) => setTimeout(listo, 20))
    })
    expect(ficha).toHaveTextContent('Merendero Solcito')
    expect(ficha).toHaveTextContent('Sin contactos publicados')
    expect(ficha).not.toHaveTextContent('0230-400')
  })
})

describe('Mi red', () => {
  const CLAVE = 'en-comunidad:mi-red:v1'
  const guardar = (...instituciones: (typeof CEIBOS)[]) => {
    window.localStorage.setItem(
      CLAVE,
      JSON.stringify(instituciones.map(({ id, nombre, localidad, tipo }) => ({ id, nombre, localidad, tipo }))),
    )
  }
  const botonDeMiRed = () => screen.getByRole('button', { name: /^Mi red/ })
  const abrirPanel = async (usuario: ReturnType<typeof userEvent.setup>) => {
    await usuario.click(botonDeMiRed())
    return screen.getByRole('dialog', { name: 'Mi red de articulación' })
  }

  it('se agrega desde la ficha y se quita desde el panel, sin guardar contactos', async () => {
    const { usuario, container } = abrir('/?origen=6')
    expect(botonDeMiRed()).toHaveTextContent('Mi red 0')
    await usuario.click(within(await efectores()).getByRole('button', { name: /Trébol/ }))
    await screen.findByRole('heading', { name: 'Teléfono' })
    await usuario.click(screen.getByRole('button', { name: 'Agregar a mi red' }))
    expect(screen.getByRole('button', { name: 'Quitar de mi red' })).toHaveFocus()
    expect(screen.getByText('Agregamos Club El Trébol (ficticio) a tu red.')).toHaveAttribute('role', 'status')
    expect(botonDeMiRed()).toHaveTextContent('Mi red 1')
    expect(window.localStorage.getItem(CLAVE)).not.toContain('0230')

    const panel = await abrirPanel(usuario)
    expect(panel).toHaveTextContent('Club El Trébol (ficticio)Clubes de barrio · Norte')
    await sinFaltasDeAccesibilidad(container)
    await usuario.click(within(panel).getByRole('button', { name: /^Quitar/ }))
    expect(panel).toHaveTextContent('Todavía no hay instituciones')
    expect(within(panel).getByRole('button', { name: 'Cerrar' })).toHaveFocus()
    expect(within(panel).getByRole('status')).toHaveTextContent('Quitamos Club El Trébol (ficticio) de tu red.')
    await usuario.click(within(panel).getByRole('button', { name: 'Cerrar' }))
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Agregar a mi red' })).toBeInTheDocument()
  })

  it('sin nada guardado no pide el listado', async () => {
    const { pedidas } = abrir('/?origen=6')
    await efectores()
    expect(pedidas).not.toContain('/api/v1/instituciones')
  })

  it('al volver reconoce lo guardado, abre su ficha y al quitar pasa el foco a la vecina', async () => {
    guardar(CEIBOS, { ...TREBOL, id: '99' })
    const { usuario } = abrir('/?origen=8')
    await efectores()
    expect(botonDeMiRed()).toHaveTextContent('Mi red 2')
    const panel = await abrirPanel(usuario)
    await within(panel).findByRole('button', { name: /^Ver ficha de Club/ })
    expect(window.localStorage.getItem(CLAVE)).toContain('"id":"7"')
    await usuario.click(within(panel).getByRole('button', { name: /^Quitar Escuela/ }))
    expect(within(panel).getByRole('button', { name: /^Quitar Club/ })).toHaveFocus()

    await usuario.click(within(panel).getByRole('button', { name: /^Ver ficha de Club/ }))
    const ficha = screen.getByRole('region', { name: 'Ficha del efector' })
    expect(ficha).toHaveTextContent('Club El Trébol')
    expect(ficha).toHaveFocus()
    expect(within(ficha).getByRole('button', { name: 'Quitar de mi red' })).toBeInTheDocument()
  })

  it('no reemplaza una institución por otra que ahora tiene su id', async () => {
    guardar({ ...CEIBOS, nombre: 'Escuela Vieja (ficticia)' })
    const { usuario, container } = abrir()
    const panel = await abrirPanel(usuario)
    expect(await within(panel).findByText(/No la encontramos como la guardaste/)).toBeInTheDocument()
    expect(panel).toHaveTextContent('Escuela Vieja (ficticia)')
    expect(panel).not.toHaveTextContent('Los Ceibos')
    expect(within(panel).queryByRole('button', { name: /^Ver ficha/ })).not.toBeInTheDocument()
    await sinFaltasDeAccesibilidad(container)
  })

  it('con la API apagada muestra los nombres y no dice que falten', async () => {
    guardar(CEIBOS)
    vi.stubGlobal('fetch', () => Promise.reject(new TypeError('Failed to fetch')))
    const usuario = userEvent.setup()
    render(<App />)
    const panel = await abrirPanel(usuario)
    expect(await within(panel).findByRole('alert')).toHaveTextContent('Tu selección sigue guardada')
    expect(panel).toHaveTextContent('Escuela Los Ceibos (ficticia)')
    expect(panel).not.toHaveTextContent('No la encontramos')

    simularApi()
    await usuario.click(within(panel).getByRole('button', { name: 'Volver a intentar' }))
    await vi.waitFor(() => {
      expect(within(panel).queryByRole('alert')).not.toBeInTheDocument()
    })
  })

  /** Guarda lo que se descarga: jsdom no descarga archivos. */
  function capturarDescargas() {
    const archivos: Blob[] = []
    const nombres: string[] = []
    vi.stubGlobal(
      'URL',
      class extends URL {
        static createObjectURL = (archivo: Blob) => {
          archivos.push(archivo)
          return 'blob:ficticio'
        }
        static revokeObjectURL = () => undefined
      },
    )
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
      nombres.push(this.download)
    })
    return { archivos, nombres }
  }

  it('muestra los contactos, descarga el Excel completo e imprime', async () => {
    guardar(TREBOL, { ...CEIBOS, nombre: 'Escuela Vieja (ficticia)' })
    const { archivos, nombres } = capturarDescargas()
    const imprimir = vi.fn()
    vi.stubGlobal('print', imprimir)

    const { usuario, container } = abrir()
    const panel = await abrirPanel(usuario)
    const boton = within(panel).getByRole('button', { name: 'Descargar Excel' })
    await vi.waitFor(() => {
      expect(boton).toBeEnabled()
    })
    expect(panel).toHaveTextContent('0230-400-0002 Confirmado desde el 1/12/2026')
    expect(panel).toHaveTextContent('Las fuentes informan distinto.')
    await sinFaltasDeAccesibilidad(container)

    await usuario.click(boton)
    await vi.waitFor(() => {
      expect(nombres).toEqual([expect.stringMatching(/^mi-red-\d{4}-\d{2}-\d{2}\.xlsx$/)])
    })
    const { filas } = leerXlsx(await (archivos[0] as Blob).arrayBuffer())
    const datos = filas.map((fila) => [fila[0], fila[6]])
    for (const telefono of ['0230-400-0001', '0230-400-0002', '0230-400-0003']) {
      expect(datos).toContainEqual(['Club El Trébol (ficticio)', telefono])
    }
    expect(datos).toContainEqual(['Escuela Vieja (ficticia)', 'No encontrada en el directorio'])
    await usuario.click(within(panel).getByRole('button', { name: 'Imprimir' }))
    expect(imprimir).toHaveBeenCalledOnce()
  })

  it('si no se puede preparar el Excel, lo avisa y deja reintentar', async () => {
    const libreria = 'write-excel-file/universal-single-thread'
    vi.doMock(libreria, () => {
      throw new TypeError('Failed to fetch dynamically imported module')
    })
    guardar(TREBOL)
    const { nombres } = capturarDescargas()
    const { usuario, container } = abrir()
    const panel = await abrirPanel(usuario)
    const boton = within(panel).getByRole('button', { name: 'Descargar Excel' })
    await vi.waitFor(() => {
      expect(boton).toBeEnabled()
    })
    await usuario.click(boton)
    expect(await within(panel).findByRole('alert')).toHaveTextContent('No pudimos preparar el archivo')
    expect(nombres).toEqual([])
    await sinFaltasDeAccesibilidad(container)

    vi.doUnmock(libreria)
    await usuario.click(boton)
    await vi.waitFor(() => {
      expect(nombres).toHaveLength(1)
    })
    expect(within(panel).queryByRole('alert')).not.toBeInTheDocument()
  })

  it.each([
    ['falla', () => Promise.reject(new TypeError('Failed to fetch'))],
    ['trae otra institución', () => Promise.resolve(Response.json({ institucion: CEIBOS, fuentes: [], revisada: null, datos: [] }))],
  ])('si una ficha %s, no deja descargar ni imprimir hasta que se resuelva', async (_, respuesta) => {
    guardar(CEIBOS, TREBOL)
    const { usuario } = abrir()
    const responder = fetch
    vi.stubGlobal('fetch', (ruta: string) => (ruta.endsWith('/instituciones/7') ? respuesta() : responder(ruta)))
    const panel = await abrirPanel(usuario)
    expect(await within(panel).findByRole('alert')).toHaveTextContent('todavía no se puede descargar ni imprimir')
    expect(within(panel).getByRole('button', { name: 'Descargar Excel' })).toBeDisabled()
    expect(within(panel).getByRole('button', { name: 'Imprimir' })).toBeDisabled()

    vi.stubGlobal('fetch', responder)
    await usuario.click(within(panel).getByRole('button', { name: 'Volver a intentar' }))
    await vi.waitFor(() => {
      expect(within(panel).getByRole('button', { name: 'Descargar Excel' })).toBeEnabled()
    })
    expect(within(panel).queryByRole('alert')).not.toBeInTheDocument()
  })

  it('si el navegador no deja guardar, lo avisa en la ficha y en el panel', async () => {
    const { usuario } = abrir('/?origen=6')
    await usuario.click(within(await efectores()).getByRole('button', { name: /Trébol/ }))
    const lleno = vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new DOMException('lleno', 'QuotaExceededError')
    })
    await usuario.click(screen.getByRole('button', { name: 'Agregar a mi red' }))
    expect(screen.getByText(/Tu navegador no permite guardar/)).toBeInTheDocument()
    const panel = await abrirPanel(usuario)
    expect(within(panel).getByText(/Tu navegador no permite guardar/)).toBeInTheDocument()
    lleno.mockRestore()
    await usuario.click(within(panel).getByRole('button', { name: /^Quitar/ }))
    expect(within(panel).queryByText(/Tu navegador no permite guardar/)).not.toBeInTheDocument()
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
