import { expect, test } from './base'
import { ADMIN, cambiarClave, ingresar, POR_QUE, SIN_CUENTA } from './cuenta'

test('la primera cuenta cambia su clave al ingresar', async ({ page }) => {
  test.skip(SIN_CUENTA, POR_QUE)
  await page.goto('/')
  await ingresar(page, { correo: ADMIN.correo, clave: ADMIN.temporal })
  const cambio = page.getByRole('dialog', { name: 'Cambiar la clave' })
  await expect(cambio.or(page.getByRole('alert'))).toBeVisible()
  if (await cambio.isVisible()) {
    await cambiarClave(page, ADMIN.temporal, ADMIN.clave)
  } else {
    // Ya la cambió una corrida anterior sobre la misma base.
    await page.getByRole('dialog').getByLabel('Clave').fill(ADMIN.clave)
    await page.getByRole('dialog').getByLabel('Clave').press('Enter')
  }
  await expect(page.getByRole('button', { name: 'Mi cuenta' })).toBeVisible()
})
