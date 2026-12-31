import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import axe from 'axe-core'
import { describe, expect, it, vi } from 'vitest'
import { CEIBOS, CLAVE, recorrido, type Servidor, simularApi, TREBOL, usuario } from './api-simulada'
import { App } from './App'
import { escribirBusqueda, leerBusqueda } from './busqueda'

const RITA = usuario({ id: 'u3', correo: 'rita@example.com', rol: 'REVISION' })
const AVISO = /Falta que el Programa lo valide: no lo uses para actuar/

function abrir(url: string, cambios: Partial<Servidor> = {}) {
  window.history.replaceState(null, '', url)
  const servidor: Servidor = { sesion: RITA, usuarios: [RITA], enviados: [], recorridos: [recorrido()], ...cambios }
  simularApi(servidor)
  const { container } = render(<App />)
  return { servidor, container, teclado: userEvent.setup() }
}

type Teclado = ReturnType<typeof userEvent.setup>
const boton = (name: string | RegExp) => screen.findByRole('button', { name })

async function sinFaltas(container: HTMLElement) {
  const { violations } = await axe.run(container, { rules: { 'color-contrast': { enabled: false } } })
  expect(violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.html).join(' ')}`)).toEqual([])
}

async function elegirEscuela(teclado: Teclado, nombre = 'Ceibos') {
  const campo = await screen.findByRole('combobox', { name: 'Escuela' })
  await teclado.clear(campo)
  await teclado.type(campo, nombre)
  await teclado.click(await screen.findByRole('option', { name: new RegExp(nombre) }))
  expect(campo).toHaveFocus()
}

async function elegirSituacion(teclado: Teclado, opcion: string | RegExp = /Situación ficticia/) {
  const lista = await screen.findByLabelText('Situación')
  await teclado.selectOptions(lista, within(lista).getByRole('option', { name: opcion }))
}

const contestar = (teclado: Teclado, pregunta: string | RegExp, respuesta: string) =>
  teclado.click(within(screen.getByRole('group', { name: pregunta })).getByRole('radio', { name: respuesta }))

const acciones = () => screen.queryAllByRole('heading', { level: 3 }).map((h) => h.textContent)
const pasoDe = async (accion: string) => within((await screen.findByRole('heading', { name: accion })).closest('li') as HTMLElement)
const consultas = () =>
  vi
    .mocked(fetch)
    .mock.calls.filter(([ruta]) => ruta === '/api/v1/recorridos/consulta')
    .map(([, pedido]) => JSON.parse(pedido?.body as string) as Record<string, unknown>)

describe('Entrar a un recorrido', () => {
  it('desde el inicio lleva la escuela en memoria, y la dirección dice solo la vista', async () => {
    const { container, teclado } = abrir('/?origen=6&alcance=radio')
    await teclado.click(await boton('Ver ficha'))
    await screen.findByRole('region', { name: 'Ficha del efector' })
    expect(screen.getAllByRole('button', { name: 'Qué hacer ante una situación' })).toHaveLength(2)
    await teclado.click(screen.getAllByRole('button', { name: 'Qué hacer ante una situación' })[0] as HTMLElement)
    expect(window.location.search).toBe('?vista=recorrido')
    expect(screen.getByRole('heading', { name: 'Qué hacer ante una situación' })).toHaveFocus()
    expect(screen.getByRole('combobox', { name: 'Escuela' })).toHaveValue(CEIBOS.nombre)
    expect(screen.getByText(/La aplicación no guarda esta consulta/)).toBeInTheDocument()
    expect(screen.getByRole('radio', { name: 'Estatal' })).toBeChecked()
    await sinFaltas(container)
    // Al volver no se repite la escuela, y al entrar otra vez se empieza de cero.
    await teclado.click(await boton('Volver al directorio'))
    expect(window.location.search).toBe('')
    await teclado.click(await boton('Qué hacer ante una situación'))
    expect(screen.getByRole('combobox', { name: 'Escuela' })).toHaveValue('')
  })

  it('una dirección con algo más se corrige', async () => {
    abrir('/?vista=recorrido&origen=6&localidad=Norte')
    expect(await screen.findByRole('combobox', { name: 'Escuela' })).toHaveValue('')
    expect(window.location.search).toBe('?vista=recorrido')
    expect(leerBusqueda('?origen=6&vista=recorrido')).toEqual({ vista: 'recorrido' })
    expect(escribirBusqueda({ origen: '6', vista: 'recorrido' })).toBe('?vista=recorrido')
  })

  it('sin nada publicado no se ofrece, y la dirección lo explica con las emergencias a la vista', async () => {
    const { teclado } = abrir('/?origen=6', { sesion: null })
    await teclado.click(await boton('Ver ficha'))
    await screen.findByText('Sin contactos publicados')
    expect(screen.queryByRole('button', { name: 'Qué hacer ante una situación' })).not.toBeInTheDocument()
  })

  it('sin cuenta y sin nada publicado, la pantalla lo dice', async () => {
    const { container } = abrir('/?vista=recorrido', { sesion: null })
    expect(await screen.findByText('Todavía no hay recorridos publicados.')).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Si hay riesgo de vida, llamá primero' })).toBeInTheDocument()
    expect(screen.queryByLabelText('Situación')).not.toBeInTheDocument()
    await sinFaltas(container)
  })

  it('con la API caída quedan los teléfonos, y se puede reintentar', async () => {
    window.history.replaceState(null, '', '/?vista=recorrido')
    vi.stubGlobal('fetch', vi.fn(() => Promise.reject(new TypeError('Failed to fetch'))))
    const { container } = render(<App />)
    expect(await screen.findByRole('alert')).toHaveTextContent('No pudimos conectarnos')
    for (const numero of ['107', '100', '911', '103']) {
      expect(container.querySelector(`a[href="tel:${numero}"]`)).toBeInTheDocument()
    }
    await sinFaltas(container)
    simularApi({ sesion: null, usuarios: [], enviados: [], recorridos: [recorrido({ estado: 'PUBLICADO' })] })
    await userEvent.click(await boton('Volver a intentar'))
    expect(await screen.findByLabelText('Situación')).toBeInTheDocument()
  })
})

describe('Consultar un recorrido', () => {
  it('muestra los pasos con su página y cambia con cada respuesta', async () => {
    const { container, teclado } = abrir('/?vista=recorrido')
    await elegirSituacion(teclado)
    expect(screen.getByText('No cubre otra cosa.')).toBeInTheDocument()
    expect(screen.getByText('Elegí la escuela y la situación para ver los pasos.')).toBeInTheDocument()
    await elegirEscuela(teclado, 'Trébol')
    expect((await pasoDe('Escuchar')).getByText('p. 101 de la guía')).toBeInTheDocument()
    expect(acciones()).toHaveLength(7)
    expect((await pasoDe('Avisar con el EOE')).getByText('Solo si la escuela tiene EOE')).toBeInTheDocument()
    expect((await pasoDe('Informar a la Inspección')).getByText('Solo si la gestión de la escuela es: estatal')).toBeInTheDocument()
    expect((await pasoDe('Coordinar con el Servicio Local')).getByText('Solo si es menor de 18 años')).toBeInTheDocument()
    expect((await pasoDe('Contactar a un servicio de salud')).getByText('Desde cuándo')).toBeInTheDocument()
    expect(screen.getByText(/no se carga en la aplicación/)).toBeInTheDocument()
    expect(screen.getByText(/El orden es orientativo/)).toBeInTheDocument()
    expect(screen.getByText('Reservar la identidad.')).toBeInTheDocument()
    expect(screen.getByText(/Guía provincial ficticia · 2023/)).toBeInTheDocument()
    await sinFaltas(container)

    await contestar(teclado, '¿Qué edad tiene?', '18 o más')
    await contestar(teclado, '¿Qué gestión tiene la escuela?', 'Comunitaria')
    await contestar(teclado, /EOE/, 'No')
    await waitFor(() => {
      expect(acciones()).toEqual(['Escuchar', 'Buscar a otro organismo', 'Recurrir al respaldo', 'Contactar a un servicio de salud'])
    })
    expect(consultas().at(-1)).toEqual({
      situacion: 'situacion-ficticia',
      version: 1,
      escuela: TREBOL.id,
      contexto: { edad: 'ADULTA', gestion: 'COMUNITARIA', conEquipoDeOrientacion: false },
    })
    await contestar(teclado, /EOE/, 'No lo sé')
    await pasoDe('Avisar con el EOE')
    expect(consultas().at(-1)?.contexto).toEqual({ edad: 'ADULTA', gestion: 'COMUNITARIA' })
  })

  it('la gestión sale de la ficha, y al cambiar de escuela no queda la anterior', async () => {
    const { teclado } = abrir('/?vista=recorrido')
    await elegirEscuela(teclado)
    expect(screen.getByRole('group', { name: '¿Qué gestión tiene la escuela?' })).toHaveAccessibleDescription(/dice su ficha/)
    await contestar(teclado, '¿Qué edad tiene?', 'Menor de 18')
    await contestar(teclado, /EOE/, 'Sí')
    await elegirEscuela(teclado, 'Trébol')
    await elegirSituacion(teclado)
    await pasoDe('Escuchar')
    expect(consultas()).toEqual([
      { situacion: 'situacion-ficticia', version: 1, escuela: TREBOL.id, contexto: { edad: 'MENOR_DE_18' } },
    ])
  })

  it('dice con qué certeza figura cada organismo y muestra su contacto en el lugar', async () => {
    const { container, teclado } = abrir('/?vista=recorrido')
    await elegirEscuela(teclado)
    await elegirSituacion(teclado)
    const local = await pasoDe('Coordinar con el Servicio Local')
    expect(local.getByText('Servicio Local para Norte:')).toBeInTheDocument()
    expect((await pasoDe('Buscar a otro organismo')).getByText(/Confirmá primero si atiende Norte/)).toBeInTheDocument()
    expect((await pasoDe('Recurrir al respaldo')).getByText(/En su lugar corresponde Servicio Zonal\.$/)).toBeInTheDocument()
    expect((await pasoDe('Contactar a un servicio de salud')).getByText(/Puede existir aunque no figure acá/)).toBeInTheDocument()

    await teclado.click(local.getByRole('button', { name: `Ver contacto de ${TREBOL.nombre}` }))
    expect(await local.findByText('0230-400-0002')).toBeInTheDocument()
    await sinFaltas(container)
    // Cambiar una respuesta no cierra lo que se estaba leyendo.
    await contestar(teclado, '¿Qué edad tiene?', 'Menor de 18')
    await waitFor(() => {
      expect(screen.queryByText('Solo si es menor de 18 años')).not.toBeInTheDocument()
    })
    expect(screen.getByText('0230-400-0002')).toBeInTheDocument()
    await teclado.click(screen.getByRole('button', { name: `Ocultar contacto de ${TREBOL.nombre}` }))
    expect(screen.queryByText('0230-400-0002')).not.toBeInTheDocument()
  })

  it('un borrador lo dice siempre; uno publicado dice quién lo validó', async () => {
    const { teclado } = abrir('/?vista=recorrido', {
      recorridos: [recorrido({ estado: 'PUBLICADO' }), recorrido({ version: 2 })],
    })
    await elegirEscuela(teclado)
    await elegirSituacion(teclado, 'Situación ficticia')
    expect(await screen.findByText(/Lo validó: Coordinación \(ficticia\), el 30\/12\/2026/)).toBeInTheDocument()
    expect(screen.queryByText(AVISO)).not.toBeInTheDocument()
    await elegirSituacion(teclado, 'Situación ficticia (borrador, versión 2)')
    expect(await screen.findByText(AVISO)).toBeInTheDocument()
    expect(screen.getByText(/Todavía no lo validó nadie/)).toBeInTheDocument()
  })

  it('si la consulta falla no deja a la vista pasos de otra respuesta, y conserva lo elegido', async () => {
    const { servidor, container, teclado } = abrir('/?vista=recorrido')
    await elegirEscuela(teclado)
    await elegirSituacion(teclado)
    await pasoDe('Escuchar')
    servidor.sinRecorridos = true
    await contestar(teclado, /EOE/, 'Sí')
    expect(await screen.findByRole('alert')).toHaveTextContent('Detalle técnico.')
    expect(acciones()).toEqual([])
    await sinFaltas(container)
    servidor.sinRecorridos = false
    await teclado.click(await boton('Volver a intentar'))
    await pasoDe('Escuchar')
    expect(consultas().at(-1)).toMatchObject({ escuela: CEIBOS.id, contexto: { gestion: 'ESTATAL', conEquipoDeOrientacion: true } })
  })

  it('una respuesta vieja que llega tarde no pisa a la actual', async () => {
    const demoradas: (() => void)[] = []
    const { teclado } = abrir('/?vista=recorrido', {
      demora: ({ contexto }) =>
        (contexto as { edad?: string }).edad === 'ADULTA'
          ? new Promise<void>((listo) => {
              demoradas.push(listo)
            })
          : undefined,
    })
    await elegirEscuela(teclado)
    await elegirSituacion(teclado)
    await contestar(teclado, '¿Qué edad tiene?', '18 o más')
    await contestar(teclado, '¿Qué edad tiene?', 'Menor de 18')
    await waitFor(() => {
      expect(screen.getByRole('region', { name: 'Pasos' })).toHaveAttribute('aria-busy', 'false')
    })
    expect(demoradas).toHaveLength(1)
    demoradas.forEach((soltar) => {
      soltar()
    })
    await new Promise((listo) => setTimeout(listo, 20))
    expect(acciones()).toContain('Coordinar con el Servicio Local')
  })

  it('al cerrar la sesión no queda nada de lo consultado', async () => {
    const { teclado } = abrir('/?vista=recorrido', { recorridos: [recorrido({ estado: 'PUBLICADO' }), recorrido({ version: 2 })] })
    await elegirEscuela(teclado)
    await elegirSituacion(teclado, /borrador/)
    await screen.findByText(AVISO)
    await teclado.click(await boton('Mi cuenta'))
    await teclado.click(await boton('Cerrar sesión'))
    await screen.findByText('Elegí la escuela y la situación para ver los pasos.')
    expect(screen.queryByText(AVISO)).not.toBeInTheDocument()
    expect(screen.getByRole('combobox', { name: 'Escuela' })).toHaveValue('')
    expect(screen.queryByRole('option', { name: /borrador/ })).not.toBeInTheDocument()
  })

  it('no deja rastro en la dirección, el historial, el almacenamiento ni la dirección de un pedido (ADR 12)', async () => {
    const { teclado } = abrir('/?vista=recorrido')
    const historial = window.history.length
    const entradas = [vi.spyOn(window.history, 'pushState'), vi.spyOn(window.history, 'replaceState')]
    await elegirEscuela(teclado)
    await elegirSituacion(teclado)
    await contestar(teclado, '¿Qué edad tiene?', 'Menor de 18')
    await pasoDe('Escuchar')
    await teclado.click(screen.getByRole('button', { name: `Ver contacto de ${TREBOL.nombre}` }))
    await screen.findByText('0230-400-0002')
    expect(window.location.search).toBe('?vista=recorrido')
    expect(window.history.length).toBe(historial)
    entradas.forEach((e) => {
      expect(e).not.toHaveBeenCalled()
      e.mockRestore()
    })
    expect(window.localStorage).toHaveLength(0)
    expect(window.sessionStorage).toHaveLength(0)
    const direcciones = vi.mocked(fetch).mock.calls.map(([ruta]) => ruta as string).join(' ')
    expect(direcciones).not.toMatch(/situacion-ficticia|MENOR_DE_18/)
  })
})

describe('Falta cargar', () => {
  it('se propone quién cumple la función, sin decir la situación ni la escuela', async () => {
    const { servidor, container, teclado } = abrir('/?vista=recorrido')
    await elegirEscuela(teclado)
    await elegirSituacion(teclado)
    const paso = await pasoDe('Contactar a un servicio de salud')
    await teclado.click(paso.getByRole('button', { name: 'Proponer quién la cumple: Salud mental y consumos' }))
    await sinFaltas(container)
    await teclado.type(paso.getByRole('combobox'), 'Trébol')
    await teclado.click(await screen.findByRole('option', { name: /Trébol/ }))
    const d = within(await screen.findByRole('dialog', { name: 'Proponer un cambio de función' }))
    expect(d.getByLabelText('Función')).toHaveValue('salud-mental-y-consumos')
    await teclado.click(d.getByRole('checkbox', { name: 'Norte' }))
    await teclado.selectOptions(d.getByLabelText('De dónde sale'), 'De un documento o un sitio')
    await teclado.type(d.getByLabelText('Nombre del documento o sitio'), 'Guía nueva')
    await teclado.click(d.getByRole('button', { name: 'Enviar la propuesta' }))
    await teclado.click(await d.findByRole('button', { name: 'Listo' }))
    expect(servidor.enviados.map((e) => e.cuerpo)).toEqual([
      {
        clase: 'COBERTURA',
        institucion: TREBOL.id,
        cobertura: { funcion: 'salud-mental-y-consumos', localidades: ['Norte'], retira: false },
        fuente: { clase: 'DOCUMENTO', nombre: 'Guía nueva', enlace: '', fecha: '' },
      },
    ])
    // Todo sigue como estaba, y se puede volver a consultar.
    expect(screen.getByRole('combobox', { name: 'Escuela' })).toHaveValue(CEIBOS.nombre)
    const antes = consultas().length
    await teclado.click(paso.getByRole('button', { name: 'Volver a consultar' }))
    await waitFor(() => {
      expect(consultas()).toHaveLength(antes + 1)
    })
  })

  it('si no está en el directorio se propone el alta, y sin cuenta se pide ingresar', async () => {
    const { teclado } = abrir('/?vista=recorrido', { sesion: null, recorridos: [recorrido({ estado: 'PUBLICADO' })] })
    await elegirEscuela(teclado)
    await elegirSituacion(teclado)
    const paso = await pasoDe('Contactar a un servicio de salud')
    await teclado.click(paso.getByRole('button', { name: /Proponer quién/ }))
    await teclado.click(paso.getByRole('button', { name: 'No está en el directorio' }))
    const d = within(await screen.findByRole('dialog', { name: 'Proponer una institución' }))
    await teclado.click(d.getByRole('button', { name: 'Ingresar para continuar' }))
    const ingreso = within(await screen.findByRole('dialog', { name: 'Ingresar' }))
    await teclado.type(ingreso.getByLabelText('Correo'), RITA.correo)
    await teclado.type(ingreso.getByLabelText('Clave'), CLAVE)
    await teclado.click(ingreso.getByRole('button', { name: 'Ingresar' }))
    expect(await d.findByLabelText('Función en la red (opcional)')).toHaveValue('salud-mental-y-consumos')
    // Ingresar no borra lo elegido.
    expect(screen.getByRole('combobox', { name: 'Escuela' })).toHaveValue(CEIBOS.nombre)
  })
})
