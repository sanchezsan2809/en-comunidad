import { esperarSinFaltas, expect, test } from './base'

test('se ve qué falta relevar en una localidad y se propone una institución ahí (RF-19 y RF-37)', async ({ page }) => {
  await page.goto('/')
  const seccion = page.getByRole('region', { name: 'Qué falta relevar' })
  const titulo = seccion.getByText('Qué falta relevar')
  await titulo.focus()
  await page.keyboard.press('Enter')
  await expect(seccion).toContainText('con coordenadas pendientes')
  await expect(seccion).toContainText('no que el servicio no exista')

  await seccion.getByLabel('Revisar una localidad').selectOption('Norte')
  // El archivo no informa territorios, así que no se puede decir que esté cubierta.
  await expect(seccion.getByRole('listitem').filter({ hasText: /^Niñez/ })).toContainText('Territorio sin informar')
  await expect(seccion.getByRole('listitem').filter({ hasText: /^Mediación/ })).toContainText('para todo el partido')
  await esperarSinFaltas(page)

  await seccion.getByRole('button', { name: 'Proponer una institución' }).click()
  await expect(page.getByRole('dialog', { name: 'Proponer una institución' })).toContainText('hay que ingresar con una cuenta')
})
