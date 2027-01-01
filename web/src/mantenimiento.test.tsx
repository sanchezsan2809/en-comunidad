import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import axe from 'axe-core'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { detalleDeVersion, pasoDeVersion, recorrido, type Servidor, simularApi, usuario } from './api-simulada'
import { App } from './App'

const ADMIN = usuario()
const EDITAR = 'Editar la versión 2 de Situación ficticia'

function abrir(cambios: Partial<Servidor> = {}) {
  window.history.replaceState(null, '', '/?vista=mantener')
  const servidor: Servidor = {
    sesion: ADMIN,
    usuarios: [ADMIN],
    enviados: [],
    versiones: [detalleDeVersion(2, 'BORRADOR', { publicada: 'v1' }), detalleDeVersion(1, 'PUBLICADO')],
    ...cambios,
  }
  simularApi(servidor)
  const { container } = render(<App />)
  return { servidor, container, teclado: userEvent.setup() }
}

const boton = (name: string | RegExp) => screen.findByRole('button', { name })
const pasos = () => screen.getAllByRole('heading', { level: 4 }).map((h) => h.textContent)

async function sinFaltas(container: HTMLElement) {
  const { violations } = await axe.run(container, { rules: { 'color-contrast': { enabled: false } } })
  expect(violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.html).join(' ')}`)).toEqual([])
}

async function completarPublicacion(teclado: ReturnType<typeof userEvent.setup>) {
  await teclado.click(await boton('Revisar y publicar'))
  await teclado.type(screen.getByLabelText('Cargo de quien lo validó'), 'Coordinación')
  await teclado.type(screen.getByLabelText('Qué día lo validó'), '2026-12-30')
  await teclado.click(screen.getByRole('checkbox', { name: /Revisé todo el contenido/ }))
}

afterEach(() => {
  vi.restoreAllMocks()
})

describe('Mantener recorridos', () => {
  it('sin cuenta pide ingresar, y con otro rol no pide nada a la API', async () => {
    const { container } = abrir({ sesion: null })
    expect(await screen.findByText('Para mantener los recorridos hay que ingresar.')).toBeInTheDocument()
    await sinFaltas(container)
  })

  it('revisión no entra, ni lo ve en su menú', async () => {
    const { teclado } = abrir({ sesion: usuario({ rol: 'REVISION' }) })
    expect(await screen.findByText('Esta pantalla es solo para administración.')).toBeInTheDocument()
    expect(vi.mocked(fetch).mock.calls.filter(([ruta]) => (ruta as string).includes('versiones'))).toEqual([])
    await teclado.click(await boton('Mi cuenta'))
    expect(screen.queryByRole('button', { name: 'Mantener recorridos' })).not.toBeInTheDocument()
  })

  it('lista las versiones con su estado, y la dirección no dice cuál se abre', async () => {
    const { container, teclado } = abrir()
    const situacion = within(await screen.findByRole('region', { name: 'Situación ficticia' }))
    expect(situacion.getAllByRole('listitem').map((li) => li.textContent)).toEqual([
      'Versión 2BorradorEditar',
      'Versión 1PublicadaLa validó: Coordinación (ficticia), el 30/12/2026Ver',
    ])
    await sinFaltas(container)
    await teclado.click(await boton('Ver la versión 1 de Situación ficticia'))
    expect(await screen.findByRole('heading', { name: 'Situación ficticia: versión 1' })).toHaveFocus()
    expect(screen.getByText('Solo si es menor de 18 años')).toBeInTheDocument()
    expect(screen.getByText('Tener a mano: Edad · Con quién cuenta')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Guardar el borrador' })).not.toBeInTheDocument()
    expect(window.location.search).toBe('?vista=mantener')
    await sinFaltas(container)
  })

  it('edita, mueve, suma y quita pasos, y guarda todo junto con sus claves', async () => {
    const { servidor, container, teclado } = abrir()
    await teclado.click(await boton(EDITAR))
    await teclado.click(await boton('Subir el paso 3'))
    expect(pasos()).toEqual(['1. Escuchar', '2. Acompañar', '3. Avisar'])
    expect(await boton('Subir el paso 2')).toHaveFocus()
    expect(screen.getByText('El paso 3 ahora es el 2.')).toBeInTheDocument()
    await teclado.keyboard('{Enter}{Enter}')
    // El primero no sube más, y no se pierde el foco.
    expect(pasos()).toEqual(['1. Acompañar', '2. Escuchar', '3. Avisar'])
    expect(await boton('Subir el paso 1')).toHaveFocus()

    await teclado.click(await boton('Quitar el paso 2'))
    await teclado.click(await boton('Editar el paso 2'))
    const avisar = within(screen.getByRole('group', { name: '2. Avisar' }))
    await teclado.type(avisar.getByLabelText('Acción'), ' a conducción')
    await teclado.selectOptions(avisar.getByLabelText('Según la edad'), 'Siempre')
    await teclado.type(avisar.getByLabelText(/^Qué tener a mano/), '{Enter}{Enter}Desde cuándo')
    await teclado.click(await boton('Agregar un paso'))
    const nuevo = within(screen.getByRole('group', { name: '3. Sin completar' }))
    await teclado.type(nuevo.getByLabelText('Acción'), 'Nuevo')
    await teclado.type(nuevo.getByLabelText('Página impresa de la guía'), '12')
    await teclado.selectOptions(nuevo.getByLabelText('A quién recurrir'), 'Servicio Local')
    await teclado.click(await boton('Agregar un cuidado'))
    const cuidado = within(screen.getByRole('group', { name: 'Cuidado 2' }))
    await teclado.type(cuidado.getByLabelText('Cuidado 2'), 'Otro')
    await teclado.type(cuidado.getByLabelText('Página impresa de la guía'), 'x')
    await sinFaltas(container)

    expect(await boton('Revisar y publicar')).toHaveAttribute('aria-disabled', 'true')
    await teclado.click(await boton('Guardar el borrador'))
    expect(await screen.findByText('Guardaste el borrador.')).toBeInTheDocument()
    const siempre = { edad: null, gestion: null, conEquipoDeOrientacion: null }
    expect(servidor.enviados).toEqual([
      {
        metodo: 'PUT',
        ruta: '/api/v1/recorridos/versiones/v2',
        cuerpo: {
          edicion: 1,
          fuente: { nombre: 'Guía provincial ficticia', enlace: '', fecha: '2023' },
          pasos: [
            { clave: 'clave-Acompañar', accion: 'Acompañar', pagina: 103, condicion: siempre, tenerAMano: [] },
            {
              clave: 'clave-Avisar',
              accion: 'Avisar a conducción',
              pagina: 102,
              condicion: { ...siempre, conEquipoDeOrientacion: false },
              destino: 'servicio-local',
              tenerAMano: ['Edad', 'Con quién cuenta', 'Desde cuándo'],
            },
            { accion: 'Nuevo', pagina: 12, condicion: siempre, destino: 'servicio-local', tenerAMano: [] },
          ],
          cuidados: [
            { texto: 'Reservar la identidad.', pagina: 201 },
            // Lo que no es un número lo rechaza la API, que dice dónde está.
            { texto: 'Otro', pagina: 0 },
          ],
        },
      },
    ])
    expect(screen.queryByText('Hay cambios sin guardar')).not.toBeInTheDocument()
    // Con lo que devolvió: el paso nuevo ya tiene su clave, y la edición es la siguiente.
    await teclado.click(await boton('Guardar el borrador'))
    await waitFor(() => {
      expect(servidor.enviados).toHaveLength(2)
    })
    expect(servidor.enviados[1]?.cuerpo).toMatchObject({ edicion: 2, pasos: [{}, {}, { clave: 'clave-Nuevo' }] })
  })

  it('si otra persona lo guardó antes, no pierde lo escrito y ofrece cargar lo último', async () => {
    const { servidor, teclado } = abrir({ conflicto: 'edicion-vencida' })
    await teclado.click(await boton(EDITAR))
    await teclado.click(await boton('Quitar el paso 1'))
    await teclado.click(await boton('Guardar el borrador'))
    expect(await screen.findByRole('alert')).toHaveTextContent('Otra persona cambió esta versión.')
    expect(pasos()).toEqual(['1. Avisar', '2. Acompañar'])
    servidor.versiones = [detalleDeVersion(2, 'BORRADOR', { edicion: 2, pasos: [pasoDeVersion(1, 'De otra persona')] })]
    await teclado.click(await boton('Descartar lo mío y cargar lo último'))
    await waitFor(() => {
      expect(pasos()).toEqual(['1. De otra persona'])
    })
    expect(screen.queryByText('Hay cambios sin guardar')).not.toBeInTheDocument()
  })

  it('pregunta antes de salir con cambios sin guardar, por cualquier camino', async () => {
    const { teclado } = abrir()
    const preguntar = vi.spyOn(window, 'confirm').mockReturnValue(false)
    await teclado.click(await boton(EDITAR))
    await teclado.click(await boton('Volver a la lista'))
    expect(preguntar).not.toHaveBeenCalled()

    await teclado.click(await boton(EDITAR))
    await teclado.click(await boton('Quitar el paso 1'))
    await teclado.click(await boton('Volver a la lista'))
    await teclado.click(await boton('Ver todo Pilar'))
    expect(preguntar).toHaveBeenCalledTimes(2)
    // El botón de volver del navegador: la dirección ya cambió cuando se pregunta.
    window.history.replaceState(null, '', '/')
    window.dispatchEvent(new PopStateEvent('popstate'))
    expect(preguntar).toHaveBeenCalledTimes(3)
    expect(window.location.search).toBe('?vista=mantener')
    expect(pasos()).toEqual(['1. Avisar', '2. Acompañar'])
    const cierre = new Event('beforeunload', { cancelable: true })
    window.dispatchEvent(cierre)
    expect(cierre.defaultPrevented).toBe(true)

    preguntar.mockReturnValue(true)
    await teclado.click(await boton('Ver todo Pilar'))
    expect(await screen.findByRole('region', { name: 'Instituciones' })).toBeInTheDocument()
    expect(window.location.search).toBe('')
  })

  it('publica después de mostrar todo el contenido y qué cambia, con cargo, fecha y confirmación', async () => {
    const { servidor, container, teclado } = abrir({
      diferencias: {
        fuente: {
          antes: { nombre: 'Guía vieja', enlace: null, fecha: null },
          despues: { nombre: 'Guía nueva', enlace: null, fecha: null },
        },
        pasos: [
          { que: ['CAMBIADO', 'MOVIDO'], antes: pasoDeVersion(3, 'Antes decía'), despues: pasoDeVersion(1, 'Ahora dice') },
          { que: ['NUEVO'], antes: null, despues: pasoDeVersion(2, 'Recién sumado') },
          { que: ['QUITADO'], antes: pasoDeVersion(4, 'Ya no está'), despues: null },
        ],
        cuidadosNuevos: [{ texto: 'Cuidado de ahora', pagina: 1 }],
        cuidadosQuitados: [{ texto: 'Cuidado de antes', pagina: 1 }],
      },
      recorridos: [recorrido({ estado: 'PUBLICADO' })],
    })
    await teclado.click(await boton(EDITAR))
    await teclado.click(await boton('Revisar y publicar'))
    expect(await screen.findByText(/Reemplaza a la versión 1, que queda retirada/)).toBeInTheDocument()
    expect(screen.getByText(/La va a ver cualquiera, sin cuenta/)).toBeInTheDocument()
    expect(await screen.findByText('Guía vieja · sin fecha')).toBeInTheDocument()
    expect(pasos()).toEqual([
      'Cambió la fuente',
      'Paso 1: cambió y se movió (era el 3)',
      'Paso 2: nuevo',
      'Paso 4: se quitó',
      'Cuidados que se quitaron',
      'Cuidados nuevos',
    ])
    await sinFaltas(container)
    await teclado.click(await boton('Volver al borrador'))
    await completarPublicacion(teclado)
    await teclado.click(screen.getByRole('button', { name: 'Publicar' }))
    expect(await screen.findByText('Publicaste la versión 2. Ya la ve cualquiera, sin cuenta.')).toBeInTheDocument()
    expect(servidor.enviados).toEqual([
      {
        metodo: 'POST',
        ruta: '/api/v1/recorridos/versiones/v2/publicacion',
        cuerpo: { edicion: 1, publicada: 'v1', cargo: 'Coordinación', fecha: '2026-12-30', sinDatosDePersonas: true },
      },
    ])
    expect(screen.queryByRole('button', { name: 'Guardar el borrador' })).not.toBeInTheDocument()
  })

  it('si la publicada cambió mientras tanto, no publica y ofrece cargar lo último', async () => {
    const { teclado } = abrir({ conflicto: 'publicacion-vencida' })
    await teclado.click(await boton(EDITAR))
    await completarPublicacion(teclado)
    await teclado.click(screen.getByRole('button', { name: 'Publicar' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Otra persona cambió esta versión.')
    await teclado.click(await boton('Cargar lo último'))
    expect(await boton('Guardar el borrador')).toBeInTheDocument()
  })

  it('crea otra versión a partir de la publicada, y la retira avisando qué pasa', async () => {
    const { servidor, container, teclado } = abrir({ versiones: [detalleDeVersion(1, 'PUBLICADO')] })
    const VER = 'Ver la versión 1 de Situación ficticia'
    await teclado.click(await boton(VER))
    await teclado.click(await boton('Crear otra versión a partir de esta'))
    expect(await screen.findByRole('heading', { name: 'Situación ficticia: versión 2' })).toBeInTheDocument()
    expect(screen.getByText('Creaste la versión 2, en borrador.')).toBeInTheDocument()
    expect(within(screen.getByRole('region', { name: 'Historial' })).getByText(/Se creó el 30\/12\/2026/)).toBeInTheDocument()
    await teclado.selectOptions(screen.getByLabelText('Comparar con'), 'Versión 1 (publicada)')
    expect(await screen.findByText('No hay diferencias.')).toBeInTheDocument()

    await teclado.click(await boton('Volver a la lista'))
    await teclado.click(await boton(VER))
    await teclado.click(await boton('Retirar'))
    expect(screen.getByText(/La situación va a quedar sin recorrido público/)).toBeInTheDocument()
    await sinFaltas(container)
    await teclado.click(await boton('Retirar la versión publicada'))
    expect(await screen.findByText(/Retiraste la versión 1/)).toBeInTheDocument()
    expect(servidor.enviados.map((e) => `${e.metodo} ${e.ruta}`)).toEqual([
      'POST /api/v1/recorridos/versiones',
      'POST /api/v1/recorridos/versiones/v1/retiro',
    ])
  })

  it('un borrador anterior a lo publicado dice por qué no se publica', async () => {
    const { teclado } = abrir({
      versiones: [detalleDeVersion(3, 'PUBLICADO'), detalleDeVersion(2, 'BORRADOR', { publicada: 'v3', sePuedePublicar: false })],
    })
    await teclado.click(await boton(EDITAR))
    expect(await screen.findByText(/Ya se publicó una versión más nueva/)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Revisar y publicar' })).not.toBeInTheDocument()
  })
})
