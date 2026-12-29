import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import axe from 'axe-core'
import { describe, expect, it } from 'vitest'
import { CLAVE, type Servidor, simularApi, TREBOL, usuario } from './api-simulada'
import { App } from './App'

const ANA = usuario({ id: 'u2', correo: 'ana@example.com', rol: 'CONSULTA' })

function abrir(url = '/', cambios: Partial<Servidor> = {}) {
  window.history.replaceState(null, '', url)
  const servidor: Servidor = { sesion: null, usuarios: [usuario(), ANA], enviados: [], ...cambios }
  simularApi(servidor)
  const { container } = render(<App />)
  return { servidor, container, teclado: userEvent.setup() }
}

const boton = (name: string | RegExp) => screen.findByRole('button', { name })
const dialogo = (name: string) => screen.findByRole('dialog', { name })

async function completarIngreso(teclado: ReturnType<typeof userEvent.setup>, correo: string, clave: string) {
  const ingreso = await dialogo('Ingresar')
  await teclado.clear(within(ingreso).getByLabelText('Correo'))
  await teclado.type(within(ingreso).getByLabelText('Correo'), correo)
  await teclado.clear(within(ingreso).getByLabelText('Clave'))
  await teclado.type(within(ingreso).getByLabelText('Clave'), `${clave}{Enter}`)
}

async function sinFaltas(container: HTMLElement) {
  const { violations } = await axe.run(container, { rules: { 'color-contrast': { enabled: false } } })
  expect(violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.html).join(' ')}`)).toEqual([])
}

describe('Sesión', () => {
  it('se ingresa, se ve con qué cuenta y se sale, sin dejar la consulta', async () => {
    const { container, teclado } = abrir()
    await teclado.click(await boton('Ingresar'))
    await sinFaltas(container)
    await completarIngreso(teclado, ANA.correo, 'otra clave')
    expect(await screen.findByRole('alert')).toHaveTextContent('no son correctos')
    expect(screen.getByLabelText('Correo')).toHaveValue(ANA.correo)

    await completarIngreso(teclado, ANA.correo, CLAVE)
    await teclado.click(await boton('Mi cuenta'))
    const menu = await dialogo('Mi cuenta')
    expect(menu).toHaveTextContent('ana@example.com, con el rol de consulta')
    expect(within(menu).queryByRole('button', { name: 'Gestionar cuentas' })).not.toBeInTheDocument()
    await teclado.click(within(menu).getByRole('button', { name: 'Cerrar sesión' }))
    expect(await boton('Ingresar')).toBeInTheDocument()
    expect(screen.getByRole('region', { name: 'Instituciones' })).toBeInTheDocument()
  })

  it('con la clave temporal pide cambiarla', async () => {
    const temporal = { ...ANA, debeCambiarClave: true }
    const { servidor, container, teclado } = abrir('/', { usuarios: [temporal] })
    await teclado.click(await boton('Ingresar'))
    await completarIngreso(teclado, ANA.correo, CLAVE)
    const cambio = await dialogo('Cambiar la clave')
    expect(cambio).toHaveTextContent('Tu clave es temporal')
    await sinFaltas(container)
    await teclado.type(within(cambio).getByLabelText('Clave temporal'), CLAVE)
    await teclado.type(within(cambio).getByLabelText('Clave nueva'), 'una frase bien larga{Enter}')
    await waitFor(() => {
      expect(cambio).not.toBeInTheDocument()
    })
    expect(servidor.enviados.at(-1)).toMatchObject({ metodo: 'PUT', cuerpo: { actual: CLAVE, nueva: 'una frase bien larga' } })
  })
})

describe('Cuentas', () => {
  it('sin cuenta invita a ingresar, y sin el rol lo explica', async () => {
    const { teclado } = abrir('/?vista=cuentas')
    await teclado.click(await boton('Ingresar con una cuenta'))
    await completarIngreso(teclado, ANA.correo, CLAVE)
    expect(await screen.findByText('Esta pantalla es solo para administración.')).toBeInTheDocument()
    expect(screen.queryByLabelText('Rol')).not.toBeInTheDocument()
  })

  it('administración crea una cuenta y ve su clave temporal una sola vez', async () => {
    const { servidor, container, teclado } = abrir('/', { sesion: usuario() })
    await teclado.click(await boton('Mi cuenta'))
    await teclado.click(await boton('Gestionar cuentas'))
    expect(await screen.findByRole('heading', { name: '2 cuentas' })).toBeInTheDocument()
    await teclado.type(screen.getByLabelText('Correo'), 'nueva@example.com')
    await teclado.selectOptions(screen.getByLabelText('Rol'), 'Revisión')
    await teclado.type(screen.getByLabelText('Institución que representa (opcional)'), 'trébol')
    await teclado.click(await screen.findByRole('option', { name: /El Trébol/ }))
    await teclado.click(await boton('Crear la cuenta'))
    expect(await screen.findByText('abcd-efgh-jkmn-pqrs')).toBeInTheDocument()
    expect(servidor.enviados).toEqual([
      {
        metodo: 'POST',
        ruta: '/api/v1/usuarios',
        cuerpo: { correo: 'nueva@example.com', rol: 'REVISION', institucion: TREBOL.id },
      },
    ])
    expect(await screen.findByRole('heading', { name: '3 cuentas' })).toBeInTheDocument()
    await sinFaltas(container)
    await teclado.click(await boton('Ya la anoté'))
    expect(screen.queryByText('abcd-efgh-jkmn-pqrs')).not.toBeInTheDocument()
  })

  it('cambia el rol, desactiva y genera otra clave', async () => {
    const { servidor, teclado } = abrir('/?vista=cuentas', { sesion: usuario() })
    await teclado.click(await boton('Cambiar rol o institución de ana@example.com'))
    const cuenta = within(screen.getByRole('heading', { name: ANA.correo }).closest('li') ?? document.body)
    await teclado.selectOptions(cuenta.getByLabelText('Rol'), 'Revisión')
    await teclado.click(cuenta.getByRole('button', { name: 'Guardar' }))
    await waitFor(() => {
      expect(cuenta.getByText('Revisión')).toBeInTheDocument()
    })
    await teclado.click(await boton('Desactivar ana@example.com'))
    expect(await screen.findByText('Desactivada: no puede ingresar')).toBeInTheDocument()
    await teclado.click(await boton('Generar otra clave para ana@example.com'))
    expect(await screen.findByText('abcd-efgh-jkmn-pqrs')).toBeInTheDocument()
    expect(servidor.enviados.map((e) => e.cuerpo)).toEqual([
      { rol: 'REVISION', institucion: null },
      { activo: false },
      { generarClave: true },
    ])
  })

  it('si la sesión vence, avisa y no se pierde lo escrito', async () => {
    const { servidor, container, teclado } = abrir('/?vista=cuentas', { sesion: usuario() })
    await screen.findByRole('heading', { name: '2 cuentas' })
    await teclado.type(screen.getByLabelText('Correo'), 'nueva@example.com')
    servidor.sesion = null
    await teclado.click(await boton('Crear la cuenta'))
    expect(await dialogo('Ingresar')).toHaveTextContent('Tu sesión venció')
    await sinFaltas(container)
    await completarIngreso(teclado, 'admin@example.com', CLAVE)
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    })
    expect(screen.getByLabelText('Correo')).toHaveValue('nueva@example.com')
    await teclado.click(await boton('Crear la cuenta'))
    expect(await screen.findByText('abcd-efgh-jkmn-pqrs')).toBeInTheDocument()
  })
})
