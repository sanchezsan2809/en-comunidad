import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import axe from 'axe-core'
import { describe, expect, it } from 'vitest'
import { CLAVE, propuesta, type Servidor, simularApi, TREBOL, usuario } from './api-simulada'
import { App } from './App'

const ANA = usuario({ id: 'u2', correo: 'ana@example.com', rol: 'CONSULTA' })

function abrir(url: string, cambios: Partial<Servidor> = {}) {
  window.history.replaceState(null, '', url)
  const servidor: Servidor = { sesion: ANA, usuarios: [ANA], enviados: [], ...cambios }
  simularApi(servidor)
  const { container } = render(<App />)
  return { servidor, container, teclado: userEvent.setup() }
}

const boton = (name: string | RegExp) => screen.findByRole('button', { name })
const dialogo = (name: string) => screen.findByRole('dialog', { name })

async function sinFaltas(container: HTMLElement) {
  const { violations } = await axe.run(container, { rules: { 'color-contrast': { enabled: false } } })
  expect(violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.html).join(' ')}`)).toEqual([])
}

async function abrirFicha(teclado: ReturnType<typeof userEvent.setup>) {
  await teclado.click(await screen.findByRole('button', { name: /El Trébol/ }))
  return screen.findByRole('region', { name: 'Ficha del efector' })
}

describe('Proponer', () => {
  it('una corrección lleva el dato que reemplaza y su fuente, y se confirma que no se publicó', async () => {
    const { servidor, container, teclado } = abrir('/?origen=6')
    await abrirFicha(teclado)
    await teclado.click(await boton('Proponer una corrección'))
    const d = within(await dialogo('Proponer una corrección'))
    expect(d.getByText(/No escribas datos de estudiantes ni de sus familias/)).toBeInTheDocument()
    await teclado.selectOptions(d.getByLabelText('Qué querés corregir o agregar'), 'Teléfono')
    const reemplaza = d.getByLabelText('Reemplaza a')
    expect(within(reemplaza).queryByRole('option', { name: '0230-400-0001' })).not.toBeInTheDocument()
    await teclado.selectOptions(reemplaza, '0230-400-0002')
    await teclado.type(d.getByLabelText('Debería decir'), '0230-400-0099')
    await teclado.selectOptions(d.getByLabelText('De dónde sale'), 'De un documento o un sitio')
    await teclado.type(d.getByLabelText('Nombre del documento o sitio'), 'Guía nueva')
    await teclado.type(d.getByLabelText('Fecha del documento (opcional)'), '5/12/2026')
    await sinFaltas(container)
    await teclado.click(d.getByRole('button', { name: 'Enviar la propuesta' }))
    expect(await d.findByText('Recibimos tu propuesta. Todavía no se publicó.')).toBeInTheDocument()
    expect(servidor.enviados).toEqual([
      {
        metodo: 'POST',
        ruta: '/api/v1/propuestas',
        cuerpo: {
          clase: 'DATO',
          institucion: TREBOL.id,
          campo: 'TELEFONO',
          dato: 'dato-0230-400-0002',
          valor: '0230-400-0099',
          fuente: { clase: 'DOCUMENTO', nombre: 'Guía nueva', enlace: '', fecha: '2026-12-05' },
        },
      },
    ])
    await sinFaltas(container)
    await teclado.click(d.getByRole('button', { name: 'Ver mis propuestas' }))
    expect(await screen.findByRole('heading', { name: '1 propuesta' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Mis propuestas' })).toHaveFocus()
  })

  it('un atributo se elige de la lista y muestra lo que dice ahora', async () => {
    const { servidor, teclado } = abrir('/?origen=6')
    await abrirFicha(teclado)
    await teclado.click(await boton('Proponer una corrección'))
    const d = within(await dialogo('Proponer una corrección'))
    await teclado.selectOptions(d.getByLabelText('Qué querés corregir o agregar'), 'Gestión')
    expect(d.getByText('Ahora dice: sin informar')).toBeInTheDocument()
    await teclado.selectOptions(d.getByLabelText('Debería decir'), 'Comunitaria')
    await teclado.selectOptions(d.getByLabelText('De dónde sale'), 'Lo confirmó la institución')
    await teclado.type(d.getByLabelText('Qué día lo confirmó'), '2026-12-01')
    await teclado.click(d.getByRole('button', { name: 'Enviar la propuesta' }))
    await d.findByText(/Recibimos/)
    expect(servidor.enviados[0]?.cuerpo).toEqual({
      clase: 'ATRIBUTO',
      institucion: TREBOL.id,
      atributo: 'GESTION',
      valor: 'COMUNITARIA',
      fuente: { clase: 'CONFIRMACION', fecha: '2026-12-01' },
    })
  })

  it('una función nueva se propone para todas las localidades, que se guardan una por una', async () => {
    const { servidor, container, teclado } = abrir('/?origen=6')
    const ficha = within(await abrirFicha(teclado))
    expect((await ficha.findByRole('heading', { name: 'Funciones en la red' })).parentElement).toHaveTextContent(
      'Servicio Local Por confirmarPara: NorteFuente: Guía ficticia',
    )
    await teclado.click(await boton('Proponer un cambio de función'))
    const d = within(await dialogo('Proponer un cambio de función'))
    await teclado.selectOptions(d.getByLabelText('Función'), 'Salud mental y consumos')
    expect(d.getByText('La ficha no dice que cumpla esta función.')).toBeInTheDocument()
    expect(d.queryByLabelText('Qué cambió')).not.toBeInTheDocument()
    expect(d.getByText(/«Territorio sin informar». No significa que atienda todo Pilar/)).toBeInTheDocument()
    await teclado.click(d.getByRole('button', { name: 'Marcar las 2' }))
    expect(d.getByRole('checkbox', { name: 'Sur' })).toBeChecked()
    await teclado.selectOptions(d.getByLabelText('De dónde sale'), 'De un documento o un sitio')
    await teclado.type(d.getByLabelText('Nombre del documento o sitio'), 'Guía nueva')
    await sinFaltas(container)
    await teclado.click(d.getByRole('button', { name: 'Enviar la propuesta' }))
    await d.findByText(/Recibimos/)
    expect(servidor.enviados[0]?.cuerpo).toEqual({
      clase: 'COBERTURA',
      institucion: TREBOL.id,
      cobertura: { funcion: 'salud-mental-y-consumos', localidades: ['Norte', 'Sur'], retira: false },
      fuente: { clase: 'DOCUMENTO', nombre: 'Guía nueva', enlace: '', fecha: '' },
    })
  })

  it('sobre una función que ya cumple, parte de lo que dice la ficha y permite retirarla', async () => {
    const { servidor, teclado } = abrir('/?origen=6')
    await abrirFicha(teclado)
    await teclado.click(await boton('Proponer un cambio de función'))
    const d = within(await dialogo('Proponer un cambio de función'))
    await teclado.selectOptions(d.getByLabelText('Función'), 'Servicio Local')
    expect(d.getByText('Ahora dice: Norte')).toBeInTheDocument()
    expect(d.getByRole('checkbox', { name: 'Norte' })).toBeChecked()
    await teclado.selectOptions(d.getByLabelText('Qué cambió'), 'Dejó de cumplir esta función')
    expect(d.queryByRole('checkbox')).not.toBeInTheDocument()
    await teclado.selectOptions(d.getByLabelText('De dónde sale'), 'Lo confirmó la institución')
    await teclado.type(d.getByLabelText('Qué día lo confirmó'), '2026-12-01')
    await teclado.click(d.getByRole('button', { name: 'Enviar la propuesta' }))
    await d.findByText(/Recibimos/)
    expect(servidor.enviados[0]?.cuerpo).toMatchObject({
      cobertura: { funcion: 'servicio-local', localidades: [], retira: true },
    })
  })

  it('sin cuenta invita a ingresar y sigue donde estaba', async () => {
    const { servidor, container, teclado } = abrir('/?origen=6', { sesion: null })
    const ficha = within(await abrirFicha(teclado))
    await ficha.findByText('0230-400-0002')
    expect(ficha.queryByRole('button', { name: 'No funciona: 0230-400-0001' })).not.toBeInTheDocument()
    await teclado.click(ficha.getByRole('button', { name: 'No funciona: 0230-400-0002' }))
    const d = within(await dialogo('Avisar que no funciona'))
    expect(d.queryByRole('button', { name: 'Avisar que no funciona' })).not.toBeInTheDocument()
    await sinFaltas(container)
    await teclado.click(d.getByRole('button', { name: 'Ingresar para continuar' }))
    const ingreso = within(await dialogo('Ingresar'))
    await teclado.type(ingreso.getByLabelText('Correo'), ANA.correo)
    await teclado.type(ingreso.getByLabelText('Clave'), `${CLAVE}{Enter}`)
    const avisar = await d.findByRole('button', { name: 'Avisar que no funciona' })
    await waitFor(() => {
      expect(avisar).toHaveFocus()
    })
    await teclado.click(avisar)
    await d.findByText(/Recibimos/)
    expect(servidor.enviados.at(-1)?.cuerpo).toEqual({ clase: 'AVISO', institucion: TREBOL.id, dato: 'dato-0230-400-0002' })
  })

  it('si la sesión vence, no se pierde lo escrito en un alta', async () => {
    const { servidor, container, teclado } = abrir('/')
    await teclado.click(await boton('Proponer una institución'))
    const d = within(await dialogo('Proponer una institución'))
    await teclado.type(d.getByLabelText('Nombre de la institución'), 'Merendero Nuevo (ficticio)')
    await teclado.selectOptions(d.getByLabelText('Localidad'), 'Norte')
    await teclado.selectOptions(d.getByLabelText('Tipo'), 'Salud')
    await teclado.type(d.getByLabelText('Horarios'), 'Lunes de 9 a 10')
    await teclado.selectOptions(d.getByLabelText('Función en la red (opcional)'), 'Servicio Local')
    expect(d.getByText(/No significa que atienda todo Pilar/)).toBeInTheDocument()
    await teclado.selectOptions(d.getByLabelText('De dónde sale'), 'De un documento o un sitio')
    await teclado.type(d.getByLabelText('Nombre del documento o sitio'), 'Guía nueva')
    await sinFaltas(container)
    servidor.sesion = null
    await teclado.click(d.getByRole('button', { name: 'Enviar la propuesta' }))
    const ingreso = within(await dialogo('Ingresar'))
    await teclado.type(ingreso.getByLabelText('Correo'), ANA.correo)
    await teclado.type(ingreso.getByLabelText('Clave'), `${CLAVE}{Enter}`)
    await waitFor(() => {
      expect(screen.queryByRole('dialog', { name: 'Ingresar' })).not.toBeInTheDocument()
    })
    expect(d.getByLabelText('Nombre de la institución')).toHaveValue('Merendero Nuevo (ficticio)')
    await teclado.click(d.getByRole('button', { name: 'Enviar la propuesta' }))
    await d.findByText(/Recibimos/)
    expect(servidor.enviados.at(-1)?.cuerpo).toEqual({
      clase: 'ALTA',
      alta: {
        nombre: 'Merendero Nuevo (ficticio)',
        localidad: 'Norte',
        tipo: 'Salud',
        direccion: null,
        datos: [{ campo: 'HORARIO', valor: 'Lunes de 9 a 10' }],
        cobertura: { funcion: 'servicio-local', localidades: [], retira: false },
      },
      fuente: { clase: 'DOCUMENTO', nombre: 'Guía nueva', enlace: '', fecha: '' },
    })
  })
})

describe('Mis propuestas', () => {
  it('sin cuenta invita a ingresar', async () => {
    abrir('/?vista=propuestas', { sesion: null })
    expect(await boton('Ingresar con una cuenta')).toBeInTheDocument()
  })

  it('de una función pedida se corrigen las localidades, no la función', async () => {
    const { servidor, container, teclado } = abrir('/?vista=propuestas', {
      propuestas: [
        propuesta({
          clase: 'COBERTURA',
          campo: null,
          valor: null,
          cobertura: { funcion: 'servicio-local', localidades: ['Norte'], retira: false },
          estado: 'CON_DATOS_PEDIDOS',
          pedido: '¿También en Sur?',
        }),
      ],
    })
    expect(await screen.findByText('Servicio Local')).toBeInTheDocument()
    await teclado.click(await boton('Completar los datos de: Cambio de función'))
    expect(screen.queryByLabelText('Función')).not.toBeInTheDocument()
    await teclado.click(screen.getByRole('checkbox', { name: 'Sur' }))
    await sinFaltas(container)
    await teclado.click(await boton('Enviar la respuesta'))
    await screen.findByText(/Recibimos tu respuesta/)
    expect(servidor.enviados.at(-1)?.cuerpo).toMatchObject({
      clase: 'COBERTURA',
      cobertura: { funcion: 'servicio-local', localidades: ['Norte', 'Sur'], retira: false },
    })
  })

  it('muestra el estado de cada una y permite completar los datos pedidos', async () => {
    const { servidor, container, teclado } = abrir('/?vista=propuestas', {
      propuestas: [
        propuesta({ estado: 'CON_DATOS_PEDIDOS', pedido: '¿En qué página?' }),
        propuesta({ id: 'p2', clase: 'ATRIBUTO', campo: null, atributo: 'GESTION', valor: 'PRIVADA', estado: 'APROBADA' }),
        propuesta({ id: 'p3', clase: 'AVISO', campo: 'CORREO', valor: null, anterior: 'x@example.com', estado: 'RECHAZADA' }),
      ],
    })
    expect(await screen.findByRole('heading', { name: '3 propuestas' })).toBeInTheDocument()
    expect(screen.getByText('Aprobada')).toBeInTheDocument()
    expect(screen.getByText('Fundación o privada')).toBeInTheDocument()
    expect(screen.getByText('Rechazada')).toBeInTheDocument()
    expect(screen.getByText('¿En qué página?')).toBeInTheDocument()

    await teclado.click(await boton('Completar los datos de: Corrección: Horarios'))
    expect(screen.getByLabelText('Debería decir')).toHaveValue('Sábados de 9 a 12')
    expect(screen.queryByLabelText('Qué querés corregir o agregar')).not.toBeInTheDocument()
    await teclado.type(screen.getByLabelText(/Tu respuesta/), 'En la 3.')
    await sinFaltas(container)
    await teclado.click(await boton('Enviar la respuesta'))
    expect(await screen.findByText(/Recibimos tu respuesta/)).toBeInTheDocument()
    expect(await screen.findByText('Pendiente de revisión')).toBeInTheDocument()
    expect(servidor.enviados.at(-1)).toEqual({
      metodo: 'POST',
      ruta: '/api/v1/propuestas/p1/respuesta',
      cuerpo: {
        clase: 'DATO',
        campo: 'HORARIO',
        valor: 'Sábados de 9 a 12',
        respuesta: 'En la 3.',
        fuente: { clase: 'DOCUMENTO', nombre: 'Guía ficticia', enlace: '', fecha: '2024' },
      },
    })
  })
})
