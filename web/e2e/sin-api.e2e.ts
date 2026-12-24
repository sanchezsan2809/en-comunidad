import { execFileSync } from 'node:child_process'
import { esperarSinFaltas, expect, test } from './base'

const compose = (...argumentos: string[]) => {
  execFileSync('docker', ['compose', ...argumentos], { cwd: '..', stdio: 'ignore' })
}

test.beforeAll(() => {
  compose('stop', 'api')
})

test.afterAll(() => {
  compose('up', '--detach', '--wait', '--pull', 'never')
})

test('con la API detenida se ven los teléfonos de emergencia', async ({ page }) => {
  await page.goto('/')
  await expect(page.getByRole('alert')).toContainText('No pudimos conectarnos')
  for (const numero of ['107', '100', '911', '103']) {
    await expect(page.locator(`a[href="tel:${numero}"]`)).toBeVisible()
  }
  await esperarSinFaltas(page)
})
