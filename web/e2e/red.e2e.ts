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

test('la ficha muestra los contactos con su fuente, su fecha y su vigencia', async ({ page }) => {
  await page.goto('/')
  await elegir(page, 'acacias', 'Centro de Salud Las Acacias')
  await page.getByRole('button', { name: 'Ver ficha' }).click()
  const ficha = page.getByRole('region', { name: 'Ficha del efector' })
  await expect(ficha).toBeFocused()

  const vigente = ficha.getByRole('listitem').filter({ hasText: '0230-400-0009' })
  await expect(vigente).toContainText('Confirmado desde el 1/12/2026')
  await expect(vigente.getByRole('link')).toHaveAttribute('href', 'https://example.com/salita')
  await expect(ficha.getByRole('listitem').filter({ hasText: '0230-400-0019' })).toContainText('Descartado')
  await expect(ficha.getByText('Las fuentes informan distinto.')).toHaveCount(2)
  await expect(ficha).toContainText('Lunes a viernes de 8 a 16')
  await expect(ficha).toContainText('Lunes a sábados de 7 a 13')
  await esperarSinFaltas(page)

  await page.keyboard.press('Tab')
  await expect(ficha.getByRole('button', { name: 'Cerrar ficha' })).toBeFocused()
  await page.keyboard.press('Enter')
  await expect(page.getByRole('button', { name: 'Ver ficha' })).toBeFocused()
})

test('«Mi red» se conserva al recargar y se maneja con el teclado', async ({ page }) => {
  await page.goto('/')
  await elegir(page, 'acacias', 'Centro de Salud Las Acacias')
  await page.getByRole('button', { name: 'Ver ficha' }).click()
  await page.getByRole('button', { name: 'Agregar a mi red' }).click()
  await elegir(page, 'ceibos', LOS_CEIBOS)
  await page.getByRole('button', { name: 'Ver ficha' }).click()
  await page.getByRole('button', { name: 'Agregar a mi red' }).click()

  await page.goto('/')
  const boton = page.getByRole('button', { name: /^Mi red/ })
  await expect(boton).toHaveText('Mi red 2')
  await boton.click()
  const panel = page.getByRole('dialog', { name: 'Mi red de articulación' })
  await expect(panel.getByRole('listitem')).toHaveCount(2)
  await expect(panel.getByRole('button', { name: /^Ver ficha/ })).toHaveCount(2)
  await esperarSinFaltas(page)
  await page.keyboard.press('Escape')
  await expect(panel).toBeHidden()
  await expect(boton).toBeFocused()

  await page.keyboard.press('Enter')
  await panel.getByRole('button', { name: `Quitar ${LOS_CEIBOS}` }).click()
  await expect(panel.getByRole('button', { name: /^Quitar Centro/ })).toBeFocused()
  await panel.getByRole('button', { name: /^Ver ficha/ }).click()
  const ficha = page.getByRole('region', { name: 'Ficha del efector' })
  await expect(ficha).toBeFocused()
  await expect(ficha).toContainText('0230-400-0009')
  await page.reload()
  await expect(boton).toHaveText('Mi red 1')
})
