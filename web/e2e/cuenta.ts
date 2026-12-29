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
