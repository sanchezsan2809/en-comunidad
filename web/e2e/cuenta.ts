import { randomUUID } from 'node:crypto'
import type { Page } from '@playwright/test'
import { expect } from './base'

const { ENCOMUNIDAD_ADMIN_CORREO: correo = '', ENCOMUNIDAD_ADMIN_CLAVE: temporal = '' } = process.env

/** La misma cuenta que crea la API al arrancar. En la CI, la clave es otra en cada corrida. */
export const ADMIN = { correo, temporal, clave: `${temporal}-cambiada` }

/** Sin esas variables, en una computadora propia se saltean las pruebas con cuenta. En la CI tienen que estar. */
export const SIN_CUENTA = !process.env.CI && (!correo || !temporal)
export const POR_QUE = 'Faltan ENCOMUNIDAD_ADMIN_CORREO y ENCOMUNIDAD_ADMIN_CLAVE, las mismas con las que se levantó la API'

export async function ingresar(page: Page, cuenta: { correo: string; clave: string }) {
  await page.getByRole('button', { name: 'Ingresar', exact: true }).first().click()
  await completarIngreso(page, cuenta)
}

export async function completarIngreso(page: Page, { correo, clave }: { correo: string; clave: string }) {
  const dialogo = page.getByRole('dialog', { name: 'Ingresar' })
  await dialogo.getByLabel('Correo').fill(correo)
  await dialogo.getByLabel('Clave').fill(clave)
  await dialogo.getByLabel('Clave').press('Enter')
}

export async function cambiarClave(page: Page, actual: string, nueva: string) {
  const dialogo = page.getByRole('dialog', { name: 'Cambiar la clave' })
  await dialogo.getByLabel('Clave temporal').fill(actual)
  await dialogo.getByLabel('Clave nueva').fill(nueva)
  await dialogo.getByRole('button', { name: 'Cambiar la clave' }).click()
  await expect(dialogo).toBeHidden()
}

/** Cada prueba usa su propia cuenta: así no dependen del orden ni de lo que dejó otra. */
export const correoNuevo = () => `prueba-${randomUUID()}@example.com`

export interface Cuenta {
  correo: string
  clave: string
}

/** Llama a la API con las cookies de la página, como lo haría la web. */
export async function pedir<T>(page: Page, metodo: string, ruta: string, data?: object): Promise<T> {
  if (metodo !== 'GET') {
    await page.request.get('/api/v1/sesion')
  }
  const token = (await page.context().cookies()).find((c) => c.name === 'XSRF-TOKEN')?.value ?? ''
  const respuesta = await page.request.fetch(ruta, { method: metodo, headers: { 'X-XSRF-TOKEN': token }, ...(data && { data }) })
  expect(respuesta.ok(), `${metodo} ${ruta}: ${String(respuesta.status())}`).toBe(true)
  return (respuesta.status() === 204 ? undefined : await respuesta.json()) as T
}

/** Hace algo con una cuenta y cierra la sesión. */
export async function como<T>(page: Page, { correo, clave }: Cuenta, hacer: () => Promise<T>): Promise<T> {
  await pedir(page, 'POST', '/api/v1/sesion', { correo, clave })
  const resultado = await hacer()
  await pedir(page, 'DELETE', '/api/v1/sesion')
  return resultado
}

/** Crea una cuenta con su clave ya cambiada. */
export async function crearCuenta(page: Page, rol: 'CONSULTA' | 'REVISION' = 'CONSULTA'): Promise<Cuenta> {
  const correo = correoNuevo()
  const clave = 'una frase bien larga'
  const temporal = await como(page, ADMIN, async () => {
    const nueva = await pedir<{ claveTemporal: string }>(page, 'POST', '/api/v1/usuarios', { correo, rol })
    return nueva.claveTemporal
  })
  await como(page, { correo, clave: temporal }, () =>
    pedir(page, 'PUT', '/api/v1/sesion/clave', { actual: temporal, nueva: clave }),
  )
  return { correo, clave }
}

export async function entrar(page: Page, cuenta: Cuenta) {
  await ingresar(page, cuenta)
  await expect(page.getByRole('dialog')).toBeHidden()
}

export async function salir(page: Page) {
  await page.getByRole('button', { name: 'Mi cuenta' }).click()
  await page.getByRole('button', { name: 'Cerrar sesión' }).click()
  await expect(page.getByRole('dialog')).toBeHidden()
}

/** Publica una institución con nombre propio y un teléfono: la propone una cuenta y la aprueba otra. */
export async function publicarInstitucion(
  page: Page,
  autora: Cuenta,
  revisora: Cuenta,
  { localidad, tipo }: { localidad: string; tipo: string },
): Promise<string> {
  const nombre = `Centro ${randomUUID().slice(0, 8)} (ficticio)`
  const alta = await como(page, autora, () =>
    pedir<{ id: string; version: number }>(page, 'POST', '/api/v1/propuestas', {
      clase: 'ALTA',
      alta: { nombre, localidad, tipo, datos: [{ campo: 'TELEFONO', valor: '0230-400-0100' }] },
      fuente: { clase: 'DOCUMENTO', nombre: 'Guía ficticia' },
    }),
  )
  await como(page, revisora, () =>
    pedir(page, 'POST', `/api/v1/propuestas/${alta.id}/aprobacion`, {
      version: alta.version,
      vigencia: 'POR_CONFIRMAR',
      contactoInstitucional: true,
    }),
  )
  return nombre
}
