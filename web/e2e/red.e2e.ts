import type { Page } from '@playwright/test'
import { esperarSinFaltas, expect, test } from './base'

const LOS_CEIBOS = 'Escuela Secundaria Los Ceibos (ficticia)'

async function elegir(page: Page, texto: string, nombre: string) {
  await page.getByRole('combobox', { name: 'Institución de partida' }).fill(texto)
  await page.getByRole('option', { name: nombre }).click()
  await expect(page.getByRole('group', { name: 'Punto de partida' })).toContainText(nombre)
}

test('el inicio muestra el listado y el mapa', async ({ page }) => {
  await page.goto('/')
  await expect(page.getByRole('button', { name: LOS_CEIBOS })).toBeVisible()
  await expect(page.locator('.sector-marker').first()).toBeVisible()
  // Que el mosaico cargue comprueba también que la política de seguridad lo permite.
  await expect(page.locator('.leaflet-tile-loaded').first()).toBeAttached()
  await expect(page.locator('.map path.leaflet-interactive')).toHaveCount(3)
  await esperarSinFaltas(page)
})

test('buscar «ceibos», ver su red y ampliarla a 5 km', async ({ page, isMobile }) => {
  await page.goto('/')
  await elegir(page, 'ceibos', LOS_CEIBOS)
  if (isMobile) {
    // La vista baja sola: el comienzo de la red se ve sin deslizar.
    await expect(page.getByRole('heading', { name: 'Referentes de articulación' })).toBeInViewport()
  }
  const trebol = page.getByRole('button', { name: 'Club Social El Trébol' })
  const merendero = page.getByRole('button', { name: 'Merendero Solcito' })
  await expect(merendero).toBeVisible()

  await page.getByText('Ampliar a 5 km').click()
  await expect(merendero).toBeHidden()
  await expect(trebol).toContainText('≈ 0,8 km')
  await esperarSinFaltas(page)

  await trebol.click()
  await expect(page.getByRole('region', { name: 'Ficha del efector' })).toContainText('Club Social El Trébol')
  await esperarSinFaltas(page)
})

test('una sede sin coordenadas no se puede ampliar a 5 km', async ({ page }) => {
  await page.goto('/')
  await elegir(page, 'solcito', 'Merendero Solcito')
  await expect(page.getByLabel('Ampliar a 5 km')).toBeDisabled()
})
