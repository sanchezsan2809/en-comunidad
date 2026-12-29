import { execFileSync } from 'node:child_process'
import type { Page } from '@playwright/test'
import { esperarSinFaltas, expect, test } from './base'

const compose = (...argumentos: string[]) => {
  execFileSync('docker', ['compose', ...argumentos], { cwd: '..', stdio: 'ignore' })
}

test.afterAll(() => {
  compose('up', '--detach', '--wait', '--pull', 'never')
})

async function esperarEmergencias(page: Page, aviso: string) {
  await page.goto('/')
  await expect(page.getByRole('alert')).toContainText(aviso)
  for (const numero of ['107', '100', '911', '103']) {
    await expect(page.locator(`a[href="tel:${numero}"]`)).toBeVisible()
  }
  await esperarSinFaltas(page)
}

test('con la base detenida se ven los teléfonos de emergencia, y al volver están los mismos datos', async ({ page }) => {
  await page.goto('/?localidad=Norte')
  await page.getByRole('button', { name: 'Club Social El Trébol' }).click()
  await page.getByRole('button', { name: 'Agregar a mi red' }).click()
  const guardada = () => page.evaluate(() => window.localStorage.getItem('en-comunidad:mi-red:v1'))
  const antes = await guardada()

  compose('stop', 'base')
  await esperarEmergencias(page, 'El directorio no está disponible')

  compose('up', '--detach', '--wait', '--pull', 'never')
  // La API se reconecta sola, sin reiniciarla. Puede tardar unos segundos: Java recuerda que no encontró la base.
  await expect
    .poll(async () => (await page.request.get('/api/v1/catalogos')).status(), { timeout: 20_000 })
    .toBe(200)
  await page.goto('/')
  await page.getByRole('button', { name: /^Mi red/ }).click()
  await expect(page.getByRole('dialog')).toContainText('Revisión documental: 24/11/2026')
  expect(await guardada()).toBe(antes)
})

test('con la API detenida se ven los teléfonos de emergencia', async ({ page }) => {
  compose('stop', 'api')
  await esperarEmergencias(page, 'No pudimos conectarnos')
})
