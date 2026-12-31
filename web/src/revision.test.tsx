import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import axe from 'axe-core'
import { describe, expect, it } from 'vitest'
import { cobertura, dato, porRevisar, propuesta, type Servidor, simularApi, TREBOL, usuario } from './api-simulada'
import { App } from './App'

const REVISORA = usuario({ id: 'u3', correo: 'rita@example.com', rol: 'REVISION' })

function abrir(url: string, cambios: Partial<Servidor> = {}) {
  window.history.replaceState(null, '', url)
  const servidor: Servidor = { sesion: REVISORA, usuarios: [REVISORA], enviados: [], ...cambios }
  const pedidas = simularApi(servidor)
  const { container } = render(<App />)
  return { servidor, pedidas, container, teclado: userEvent.setup() }
}

const boton = (name: string | RegExp) => screen.findByRole('button', { name })

async function sinFaltas(container: HTMLElement) {
  const { violations } = await axe.run(container, { rules: { 'color-contrast': { enabled: false } } })
  expect(violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.html).join(' ')}`)).toEqual([])
}

const TELEFONO = porRevisar(
  { campo: 'TELEFONO', dato: 'd1', valor: '0230-400-0099', anterior: '0230-400-0001', version: 2 },
  { tieneContactos: true, actuales: [dato('0230-400-0001')] },
)

describe('Bandeja', () => {
  it('sin cuenta invita a ingresar, y sin el rol lo explica', async () => {
    abrir('/?vista=revision', { sesion: null })
    expect(await boton('Ingresar con una cuenta')).toBeInTheDocument()
  })

  it('con el rol de consulta no pide la bandeja', async () => {
    abrir('/?vista=revision', { sesion: usuario({ rol: 'CONSULTA' }) })
    expect(await screen.findByText('Esta pantalla es solo para quienes revisan.')).toBeInTheDocument()
    expect(screen.queryByLabelText('Estado')).not.toBeInTheDocument()
  })

  it('compara, aprueba con la versión que se vio y vuelve a pedir el directorio', async () => {
    const { servidor, pedidas, container, teclado } = abrir('/', { bandeja: [TELEFONO] })
    await teclado.click(await boton('Mi cuenta'))
    await teclado.click(await boton('Revisar propuestas'))
    const item = within((await screen.findByRole('heading', { name: /^Corrección: Teléfono/ })).closest('li') ?? document.body)
    expect(item.getByRole('heading', { name: 'La ficha dice' }).parentElement).toHaveTextContent('0230-400-0001')
    expect(item.getByRole('heading', { name: 'Se propone' }).parentElement).toHaveTextContent('0230-400-0099')
    await teclado.click(item.getByRole('button', { name: /^Aprobar:/ }))
    await teclado.selectOptions(item.getByLabelText('Vigencia'), 'Confirmado: lo comprobé con la institución')
    await teclado.click(item.getByRole('checkbox', { name: /es de la institución y no de una persona/ }))
    await sinFaltas(container)
    const antes = pedidas.filter((r) => r === '/api/v1/instituciones').length
    await teclado.click(item.getByRole('button', { name: 'Aprobar y publicar' }))
    expect(await screen.findByText('Aprobaste la propuesta. El cambio ya está publicado.')).toBeInTheDocument()
    expect(await screen.findByText('No hay ninguna en este estado.')).toBeInTheDocument()
    expect(servidor.enviados).toEqual([
      {
        metodo: 'POST',
        ruta: '/api/v1/propuestas/p1/aprobacion',
        cuerpo: { version: 2, vigencia: 'CONFIRMADO', contactoInstitucional: true },
      },
    ])
    await waitFor(() => {
      expect(pedidas.filter((r) => r === '/api/v1/instituciones').length).toBeGreaterThan(antes)
    })
  })

  it('si otra persona ya la resolvió, lo dice y no pierde lo elegido', async () => {
    const { teclado } = abrir('/?vista=revision', { bandeja: [porRevisar()], conflicto: 'propuesta-modificada' })
    await teclado.click(await boton(/^Rechazar:/))
    await teclado.selectOptions(screen.getByLabelText('Motivo'), 'Ya figura en el directorio')
    await teclado.click(await boton('Rechazar la propuesta'))
    expect(await screen.findByRole('alert')).toHaveTextContent('Otra persona ya cambió esta propuesta.')
    expect(screen.getByLabelText('Motivo')).toHaveValue('YA_FIGURA')
  })

  it('explica por qué no se puede aprobar la propia, y avisa si un alta repite un nombre', async () => {
    const { container, teclado } = abrir('/?vista=revision', {
      bandeja: [
        porRevisar({}, { propia: true, puedeAprobar: false }),
        porRevisar(
          {
            id: 'p2',
            clase: 'ALTA',
            institucion: null,
            campo: null,
            valor: null,
            alta: { nombre: 'Club El Trébol (ficticio)', localidad: 'Norte', tipo: 'Salud', direccion: null, datos: [], cobertura: null },
          },
          { mismoNombre: [{ id: TREBOL.id, nombre: TREBOL.nombre }] },
        ),
      ],
    })
    await teclado.click(await boton(/^Aprobar: Corrección/))
    expect(screen.getByText(/porque no representás a esta institución/)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Aprobar y publicar' })).not.toBeInTheDocument()
    expect(screen.getByText(/Ya hay 1 institución con ese nombre/)).toBeInTheDocument()
    await sinFaltas(container)
  })

  it('compara el territorio, avisa si la función se ve siempre y al retirarla no pide la vigencia', async () => {
    const comun = { clase: 'COBERTURA', campo: null, valor: null } as const
    const { servidor, container, teclado } = abrir('/?vista=revision', {
      bandeja: [
        porRevisar(
          { ...comun, cobertura: { funcion: 'servicio-local', localidades: [], retira: true } },
          { coberturaActual: cobertura() },
        ),
        porRevisar({ ...comun, id: 'p2', cobertura: { funcion: 'cultura', localidades: ['Norte', 'Sur'], retira: false } }),
      ],
    })
    const [retiro, nueva] = (await screen.findAllByRole('listitem')).map((li) => within(li))
    if (!retiro || !nueva) {
      throw new Error('Faltan propuestas')
    }
    expect(retiro.getByRole('heading', { name: 'La ficha dice' }).parentElement).toHaveTextContent('Servicio LocalNorte')
    expect(retiro.getByRole('heading', { name: 'Se propone' }).parentElement).toHaveTextContent('Deja de cumplirla')
    expect(nueva.getByText('No dice que cumpla esta función.')).toBeInTheDocument()
    expect(nueva.getByRole('heading', { name: 'Se propone' }).parentElement).toHaveTextContent('CulturaNorte, Sur')
    await teclado.click(nueva.getByRole('button', { name: /^Aprobar:/ }))
    expect(nueva.getByText(/se muestran en todas las consultas/)).toBeInTheDocument()
    expect(nueva.getByLabelText('Vigencia')).toBeInTheDocument()
    await teclado.click(retiro.getByRole('button', { name: /^Aprobar:/ }))
    expect(retiro.queryByText(/se muestran en todas las consultas/)).not.toBeInTheDocument()
    expect(retiro.queryByLabelText('Vigencia')).not.toBeInTheDocument()
    await sinFaltas(container)
    await teclado.click(retiro.getByRole('button', { name: 'Aprobar y publicar' }))
    await screen.findByText('Aprobaste la propuesta. El cambio ya está publicado.')
    expect(servidor.enviados[0]?.cuerpo).toEqual({ version: 0, contactoInstitucional: false })
  })

  it('filtra por estado y muestra el motivo de un rechazo', async () => {
    const { teclado } = abrir('/?vista=revision', {
      bandeja: [porRevisar({ estado: 'RECHAZADA', clase: 'BORRADA', campo: null, valor: null, fuente: null, motivo: 'DATOS_DE_UNA_PERSONA' })],
    })
    expect(await screen.findByText('No hay ninguna en este estado.')).toBeInTheDocument()
    await teclado.selectOptions(screen.getByLabelText('Estado'), 'Rechazada')
    expect(await screen.findByText('Contiene datos de una persona')).toBeInTheDocument()
    expect(screen.getByText('Se borró lo que decía.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /^Aprobar/ })).not.toBeInTheDocument()
  })
})

describe('Historial', () => {
  it('está en la ficha de quien revisa, y dice si la aprobó la misma persona', async () => {
    const { container, teclado } = abrir('/?origen=6')
    await teclado.click(await screen.findByRole('button', { name: /El Trébol/ }))
    await teclado.click(await boton('Historial de cambios'))
    const historial = await screen.findByRole('region', { name: 'Historial' })
    expect(await within(historial).findByText('Fundación o privada')).toBeInTheDocument()
    expect(historial).toHaveTextContent('Aprobó: ana@example.com (revisión) · la misma persona, que representa a la institución')
    expect(historial).toHaveTextContent('Antes: Niñez: Norte')
    expect(historial).toHaveTextContent('Después: Dejó de cumplir esa función')
    expect(historial).toHaveTextContent('Carga inicial del directorio')
    await sinFaltas(container)
  })

  it('no aparece con el rol de consulta', async () => {
    const { teclado } = abrir('/?origen=6', { sesion: usuario({ rol: 'CONSULTA' }) })
    await teclado.click(await screen.findByRole('button', { name: /El Trébol/ }))
    expect(await boton('Proponer una corrección')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Historial de cambios' })).not.toBeInTheDocument()
  })
})

it('«Mis propuestas» dice por qué se rechazó', async () => {
  abrir('/?vista=propuestas', {
    propuestas: [
      propuesta({ estado: 'RECHAZADA', motivo: 'NO_SE_PUDO_COMPROBAR' }),
      propuesta({ id: 'p2', estado: 'RECHAZADA', clase: 'BORRADA', valor: null, fuente: null, motivo: 'DATOS_DE_UNA_PERSONA' }),
    ],
  })
  expect(await screen.findByText('No se pudo comprobar')).toBeInTheDocument()
  expect(screen.getByText('Contiene datos de una persona')).toBeInTheDocument()
  expect(screen.getByText('se borró')).toBeInTheDocument()
})
