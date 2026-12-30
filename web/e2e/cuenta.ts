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

/** Crea una cuenta de consulta llamando a la API, y cierra la sesión de administración. */
export async function crearCuenta(page: Page): Promise<{ correo: string; clave: string }> {
  const pedir = async (metodo: string, ruta: string, data?: object) => {
    const token = (await page.context().cookies()).find((c) => c.name === 'XSRF-TOKEN')?.value ?? ''
    const respuesta = await page.request.fetch(ruta, { method: metodo, headers: { 'X-XSRF-TOKEN': token }, ...(data && { data }) })
    expect(respuesta.ok()).toBe(true)
    return respuesta
  }
  const correo = correoNuevo()
  const clave = 'una frase bien larga'
  await pedir('GET', '/api/v1/sesion')
  await pedir('POST', '/api/v1/sesion', { correo: ADMIN.correo, clave: ADMIN.clave })
  const nueva = await pedir('POST', '/api/v1/usuarios', { correo, rol: 'CONSULTA' })
  const { claveTemporal } = (await nueva.json()) as { claveTemporal: string }
  await pedir('DELETE', '/api/v1/sesion')
  await pedir('GET', '/api/v1/sesion')
  await pedir('POST', '/api/v1/sesion', { correo, clave: claveTemporal })
  await pedir('PUT', '/api/v1/sesion/clave', { actual: claveTemporal, nueva: clave })
  await pedir('DELETE', '/api/v1/sesion')
  return { correo, clave }
}
