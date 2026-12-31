import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import axe from 'axe-core'
import { describe, expect, it, vi } from 'vitest'
import {
  acuerdo,
  CEIBOS,
  CONSTANCIA,
  CULTURA,
  parte,
  recorrido,
  type Servidor,
  simularApi,
  TREBOL,
  usuario,
  version,
} from './api-simulada'
import { App } from './App'

const ANA = usuario({ id: 'u2', correo: 'ana@example.com', rol: 'CONSULTA', institucion: { id: CEIBOS.id, nombre: CEIBOS.nombre } })
const RITA = usuario({ id: 'u3', correo: 'rita@example.com', rol: 'REVISION' })
const PENDIENTE = version({ estado: 'PENDIENTE', conformidades: [] })

function abrir(url: string, cambios: Partial<Servidor> = {}) {
  window.history.replaceState(null, '', url)
  const servidor: Servidor = { sesion: ANA, usuarios: [ANA, RITA], enviados: [], ...cambios }
  simularApi(servidor)
  const { container } = render(<App />)
  return { servidor, container, teclado: userEvent.setup() }
}

/** La ficha de Los Ceibos. */
async function abrirFicha(cambios: Partial<Servidor> = {}) {
  const abierta = abrir('/?origen=6', cambios)
  await abierta.teclado.click(await boton('Ver ficha'))
  await screen.findByText('Contactos y fuentes cargados')
  return abierta
}

const boton = (name: string | RegExp) => screen.findByRole('button', { name })
const seccion = async () => within(await screen.findByRole('region', { name: 'Acuerdos' }))
const pedidosDeAcuerdos = () => vi.mocked(fetch).mock.calls.map(([ruta]) => ruta as string).filter((r) => r.includes('acuerdos'))

async function sinFaltas(container: HTMLElement) {
  const { violations } = await axe.run(container, { rules: { 'color-contrast': { enabled: false } } })
  expect(violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.html).join(' ')}`)).toEqual([])
}

async function completarConstancia(teclado: ReturnType<typeof userEvent.setup>) {
  await teclado.type(screen.getByLabelText('Cargo de quien lo decidió'), 'Secretaría')
  await teclado.selectOptions(screen.getByLabelText('Por qué medio'), 'Reunión')
  await teclado.type(screen.getByLabelText('Qué día lo decidió'), '2026-12-20')
}

describe('Acuerdos en la ficha', () => {
  it('sin cuenta no se muestran ni se piden', async () => {
    await abrirFicha({ sesion: null, acuerdos: [acuerdo()] })
    expect(screen.queryByRole('region', { name: 'Acuerdos' })).not.toBeInTheDocument()
    expect(pedidosDeAcuerdos()).toEqual([])
  })

  it('con la clave temporal tampoco', async () => {
    await abrirFicha({ sesion: { ...ANA, debeCambiarClave: true }, acuerdos: [acuerdo()] })
    expect(screen.queryByRole('region', { name: 'Acuerdos' })).not.toBeInTheDocument()
    expect(pedidosDeAcuerdos()).toEqual([])
  })

  it('muestra cada estado, cómo confirmó cada parte y que no es un convenio; al cerrar la sesión desaparece', async () => {
    const { container, teclado } = await abrirFicha({
      acuerdos: [
        acuerdo({ id: 'a1', anteriores: [version({ estado: 'REEMPLAZADA', proposito: 'Lo de antes' })] }),
        acuerdo({ id: 'a2', situacion: 'POR_VENCER', partes: [parte(CULTURA), parte(CEIBOS)] }),
        acuerdo({ id: 'a3', situacion: 'VENCIDO', vigente: version({ vencida: true, vencimiento: '2026-12-01' }) }),
        acuerdo({ id: 'a4', situacion: 'DE_BAJA', baja: '2026-12-30T15:00:00Z' }),
        acuerdo({ id: 'a5', situacion: 'EN_CONFIRMACION', vigente: null, pendiente: PENDIENTE }),
        acuerdo({ id: 'a6', situacion: 'RECHAZADO', vigente: null, anteriores: [version({ estado: 'RECHAZADA' })] }),
        acuerdo({
          id: 'a7',
          situacion: 'DE_BAJA',
          borrado: true,
          partes: [parte(CEIBOS, { contacto: null }), parte(TREBOL, { contacto: null })],
          vigente: version({ proposito: null }),
        }),
      ],
    })
    const acuerdos = await seccion()
    expect(await acuerdos.findByText('Por vencer')).toBeInTheDocument()
    expect(acuerdos.getByText('Registra un acuerdo de trabajo. No reemplaza un convenio firmado.')).toBeInTheDocument()
    expect(acuerdos.getAllByRole('heading', { level: 5 }).map((h) => h.textContent)).toEqual([
      'Esperan conformidad',
      'Vigentes',
      'Terminados',
    ])
    expect(acuerdos.getByRole('heading', { name: `Con ${CULTURA.nombre}` })).toBeInTheDocument()
    expect(acuerdos.getAllByText('Confirmado por la institución').length).toBeGreaterThan(0)
    expect(acuerdos.getAllByText('Confirmado por constancia').length).toBeGreaterThan(0)
    expect(acuerdos.getAllByText('Constancia: Secretaría (ficticia) · nota · 20/12/2026').length).toBeGreaterThan(0)
    expect(acuerdos.getAllByText('Falta su conformidad').length).toBeGreaterThan(0)
    expect(acuerdos.getByText('1/12/2026')).toBeInTheDocument()
    expect(acuerdos.getByText(/Se borró lo que decía/)).toBeInTheDocument()
    expect(acuerdos.queryByRole('button')).not.toBeInTheDocument()
    await sinFaltas(container)

    await teclado.click(await boton('Mi cuenta'))
    await teclado.click(await boton('Cerrar sesión'))
    await waitFor(() => {
      expect(screen.queryByRole('region', { name: 'Acuerdos' })).not.toBeInTheDocument()
    })
  })

  it('carga uno con otra institución, y pide no escribir datos de personas', async () => {
    const { servidor, container, teclado } = await abrirFicha({ puedeCargarAcuerdos: true })
    await teclado.click(await boton('Cargar un acuerdo'))
    const buscador = screen.getByRole('combobox', { name: 'Con qué institución' })
    await teclado.type(buscador, 'Ceibos')
    await teclado.click(await screen.findByRole('option', { name: /Ceibos/ }))
    expect(screen.getByRole('alert')).toHaveTextContent('elegí otra')
    await teclado.clear(buscador)
    await teclado.type(buscador, 'Trébol')
    await teclado.click(await screen.findByRole('option', { name: /Trébol/ }))
    expect(screen.getByText(/No escribas nombres, datos de estudiantes ni la situación/)).toBeInTheDocument()
    await teclado.type(screen.getByLabelText('Propósito'), 'Talleres')
    for (const [lugar, cargo] of [[CEIBOS, 'Dirección'], [TREBOL, 'Coordinación']] as const) {
      const contacto = within(screen.getByRole('group', { name: `Contacto en ${lugar.nombre}` }))
      await teclado.type(contacto.getByLabelText('Cargo'), cargo)
      await teclado.type(contacto.getByLabelText('Vía de contacto institucional'), '107')
    }
    await teclado.click(screen.getByRole('checkbox', { name: /son de las instituciones/ }))
    await sinFaltas(container)
    await teclado.click(await boton('Cargar el acuerdo'))
    expect(await screen.findByText(/^Cargaste el acuerdo/)).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Acuerdos' })).toHaveFocus()
    expect(screen.queryByLabelText('Propósito')).not.toBeInTheDocument()
    expect(servidor.enviados).toEqual([
      {
        metodo: 'POST',
        ruta: '/api/v1/acuerdos',
        cuerpo: {
          partes: [
            { institucion: '6', cargo: 'Dirección', via: '107' },
            { institucion: '7', cargo: 'Coordinación', via: '107' },
          ],
          proposito: 'Talleres',
          contactoInstitucional: true,
        },
      },
    ])
  })

  it('acepta con la propia cuenta, también para ratificar', async () => {
    const { servidor, teclado } = await abrirFicha({
      acuerdos: [
        acuerdo({
          situacion: 'EN_CONFIRMACION',
          vigente: null,
          pendiente: PENDIENTE,
          partes: [parte(CEIBOS, { acepta: 'CUENTA', decide: 'CUENTA' }), parte(TREBOL)],
        }),
        acuerdo({
          id: 'a2',
          partes: [parte(CULTURA), parte(CEIBOS, { acepta: 'CUENTA' })],
          vigente: version({
            conformidades: [
              { institucion: CEIBOS.id, forma: 'CONSTANCIA', registrada: '2026-12-28T15:00:00Z', ratificada: null, constancia: CONSTANCIA },
            ],
          }),
        }),
      ],
    })
    expect(await boton(/^Rechazar \(/)).toBeInTheDocument()
    await teclado.click(await boton(/^Ratificar la constancia \(/))
    await teclado.click(await boton('Aceptar el acuerdo'))
    await screen.findByText('Registramos la conformidad.')
    await teclado.click(await boton(/^Aceptar \(/))
    expect(screen.queryByLabelText('Por qué medio')).not.toBeInTheDocument()
    await teclado.click(await boton('Aceptar el acuerdo'))
    await waitFor(() => {
      expect(servidor.enviados.map((e) => [e.ruta, e.cuerpo])).toEqual([
        ['/api/v1/acuerdos/a2/versiones/1/conformidad', { institucion: '6' }],
        ['/api/v1/acuerdos/a1/versiones/1/conformidad', { institucion: '6' }],
      ])
    })
  })

  it('quien revisa registra una constancia, sin lugar para nombres, y ve quién hizo cada cosa', async () => {
    const { servidor, container, teclado } = await abrirFicha({
      sesion: RITA,
      acuerdos: [
        acuerdo({
          situacion: 'EN_CONFIRMACION',
          vigente: null,
          pendiente: PENDIENTE,
          veHistorial: true,
          partes: [parte(CEIBOS, { acepta: 'CONSTANCIA' }), parte(TREBOL, { acepta: 'CONSTANCIA', decide: 'CONSTANCIA' })],
        }),
      ],
    })
    expect(await boton(new RegExp(`^Registrar la conformidad de ${CEIBOS.nombre.replace(/[()]/g, '\\$&')}`))).toBeInTheDocument()
    expect(screen.getAllByRole('button', { name: /^Registrar el rechazo/ })).toHaveLength(1)
    await teclado.click(await boton(/^Registrar el rechazo/))
    await completarConstancia(teclado)
    await teclado.click(await boton(/^Historial \(/))
    expect(await screen.findByText('Lo registró rita@example.com')).toBeInTheDocument()
    expect(screen.getByText('Se cargó el acuerdo (versión 1)')).toBeInTheDocument()
    await sinFaltas(container)
    await teclado.click(await boton('Registrar el rechazo'))
    await screen.findByText('Registramos el rechazo.')
    expect(servidor.enviados).toEqual([
      {
        metodo: 'POST',
        ruta: '/api/v1/acuerdos/a1/versiones/1/rechazo',
        cuerpo: { institucion: '7', constancia: { cargo: 'Secretaría', medio: 'REUNION', fecha: '2026-12-20' } },
      },
    ])
  })

  it('propone un cambio, corrige su contacto y da de baja con una confirmación', async () => {
    const mio = acuerdo({ partes: [parte(CEIBOS, { decide: 'CUENTA' }), parte(TREBOL)], puedeProponer: true })
    const { servidor, container, teclado } = await abrirFicha({ acuerdos: [mio, { ...mio, id: 'a2' }, { ...mio, id: 'a3' }] })
    const items = (await (await seccion()).findAllByRole('listitem')).map((li) => within(li))
    const [uno, dos, tres] = items
    if (!uno || !dos || !tres) {
      throw new Error('Faltan acuerdos')
    }
    await teclado.click(uno.getByRole('button', { name: /^Proponer un cambio o renovar/ }))
    expect(uno.getByText(/no cambia hasta que la acepten las dos/)).toBeInTheDocument()
    expect(uno.getByLabelText('Propósito')).toHaveValue('Talleres para estudiantes')
    await teclado.type(uno.getByLabelText('Vence el (opcional)'), '2099-12-31')
    await teclado.click(dos.getByRole('button', { name: /^Cambiar el contacto/ }))
    await teclado.clear(dos.getByLabelText('Cargo'))
    await teclado.type(dos.getByLabelText('Cargo'), 'Vicedirección')
    await teclado.click(dos.getByRole('checkbox'))
    await teclado.click(tres.getByRole('button', { name: /^Dar de baja/ }))
    expect(tres.getByText(/Es final/)).toBeInTheDocument()
    expect(tres.getByRole('checkbox', { name: 'Entiendo que no se puede deshacer' })).toBeRequired()
    await teclado.click(tres.getByRole('checkbox'))
    await sinFaltas(container)
    await teclado.click(uno.getByRole('button', { name: 'Proponer el cambio' }))
    await screen.findByText(/^Propusiste un cambio/)
    await teclado.click(dos.getByRole('button', { name: 'Guardar el contacto' }))
    await screen.findByText('Cambiaste el contacto.')
    await teclado.click(tres.getByRole('button', { name: 'Dar de baja el acuerdo' }))
    await screen.findByText('El acuerdo quedó dado de baja.')
    expect(screen.getByRole('heading', { name: 'Terminados' })).toBeInTheDocument()
    expect(servidor.enviados.map((e) => [e.metodo, e.ruta, e.cuerpo])).toEqual([
      ['POST', '/api/v1/acuerdos/a1/versiones', { proposito: 'Talleres para estudiantes', vencimiento: '2099-12-31' }],
      ['PUT', '/api/v1/acuerdos/a2/partes/6', { cargo: 'Vicedirección', via: '0230-400-0006', contactoInstitucional: true }],
      ['POST', '/api/v1/acuerdos/a3/baja', { institucion: '6' }],
    ])
  })

  it('borra los textos quien revisa', async () => {
    const { servidor, teclado } = await abrirFicha({ sesion: RITA, acuerdos: [acuerdo({ puedeBorrarTextos: true })] })
    await teclado.click(await boton(/^Borrar los textos \(/))
    await teclado.click(screen.getByRole('checkbox', { name: 'Entiendo que no se puede deshacer' }))
    await teclado.click(await boton('Borrar los textos'))
    await screen.findByText(/^Borraste los textos/)
    expect(servidor.enviados.map((e) => e.ruta)).toEqual(['/api/v1/acuerdos/a1/borrado'])
  })

  it('si otra persona se adelantó, lo dice y actualiza lo que se ve', async () => {
    const { servidor, teclado } = await abrirFicha({
      conflicto: 'version-resuelta',
      acuerdos: [
        acuerdo({ situacion: 'EN_CONFIRMACION', vigente: null, pendiente: PENDIENTE, partes: [parte(CEIBOS, { acepta: 'CUENTA' }), parte(TREBOL)] }),
      ],
    })
    await teclado.click(await boton(/^Aceptar \(/))
    servidor.acuerdos = [acuerdo()]
    await teclado.click(await boton('Aceptar el acuerdo'))
    expect(await screen.findByRole('alert')).toHaveTextContent('Esta versión ya no está pendiente.')
    expect(await screen.findByRole('heading', { name: 'Vigentes' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /^Aceptar \(/ })).not.toBeInTheDocument()
  })

  it('si la sesión venció pide ingresar, y si falla la consulta se puede reintentar', async () => {
    const { servidor, teclado } = await abrirFicha({ sinAcuerdos: true, acuerdos: [acuerdo({ veHistorial: true })] })
    expect(await screen.findByText(/No pudimos cargar los acuerdos/)).toBeInTheDocument()
    servidor.sinAcuerdos = false
    await teclado.click(await boton('Volver a intentar'))
    await screen.findByRole('heading', { name: 'Vigentes' })
    servidor.sesion = null
    await teclado.click(await boton(/^Historial \(/))
    expect(await screen.findByRole('dialog')).toBeInTheDocument()
  })
})

describe('Acuerdos en un recorrido', () => {
  async function consultar(cambios: Partial<Servidor>) {
    const abierto = abrir('/?vista=recorrido', { recorridos: [recorrido({ estado: 'PUBLICADO' })], ...cambios })
    const campo = await screen.findByRole('combobox', { name: 'Escuela' })
    await abierto.teclado.type(campo, 'Ceibos')
    await abierto.teclado.click(await screen.findByRole('option', { name: /Ceibos/ }))
    await abierto.teclado.selectOptions(screen.getByLabelText('Situación'), 'Situación ficticia')
    await screen.findByRole('heading', { name: 'Coordinar con el Servicio Local' })
    return abierto
  }

  it('dice con qué organismo hay uno vigente, y el pedido no dice la situación', async () => {
    const { container } = await consultar({
      acuerdos: [
        acuerdo(),
        acuerdo({ id: 'a2', situacion: 'VENCIDO', partes: [parte(CEIBOS), parte(CULTURA)] }),
      ],
    })
    const avisos = await screen.findAllByText('Tu escuela tiene un acuerdo vigente')
    expect(avisos).toHaveLength(1)
    const organismo = avisos[0]?.closest('li')
    expect(organismo).toHaveTextContent(TREBOL.nombre)
    expect(organismo).toHaveTextContent('Talleres para estudiantes')
    expect(organismo).toHaveTextContent('Dirección de 7 · 0230-400-0007')
    expect(pedidosDeAcuerdos()).toEqual(['/api/v1/instituciones/6/acuerdos'])
    await sinFaltas(container)
  })

  it('sin cuenta no dice nada', async () => {
    await consultar({ sesion: null, acuerdos: [acuerdo()] })
    expect(screen.queryByText('Tu escuela tiene un acuerdo vigente')).not.toBeInTheDocument()
    expect(pedidosDeAcuerdos()).toEqual([])
  })

  it('si no se pueden buscar lo avisa, y los pasos quedan', async () => {
    const { servidor, teclado } = await consultar({ sinAcuerdos: true, acuerdos: [acuerdo()] })
    expect(await screen.findByText(/No pudimos buscar los acuerdos de tu escuela/)).toBeInTheDocument()
    servidor.sinAcuerdos = false
    await teclado.click(await boton('Volver a buscar los acuerdos'))
    expect(await screen.findByText('Tu escuela tiene un acuerdo vigente')).toBeInTheDocument()
  })
})
