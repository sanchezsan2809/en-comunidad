import { readFile } from 'node:fs/promises'
import type { Page } from '@playwright/test'
import { leerXlsx } from '../src/leer-xlsx'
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
  await expect(panel.getByRole('heading', { level: 3 })).toHaveCount(2)
  await expect(panel.getByRole('button', { name: 'Descargar Excel' })).toBeEnabled()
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

/** El archivo con la librería que arma el Excel. */
const LIBRERIA = /\/assets\/universal-single-thread-/

test('«Mi red» reconoce lo guardado con el número anterior y actualiza su enlace', async ({ page }) => {
  await page.goto('/')
  const id = await page.evaluate(async () => {
    const respuesta = await fetch('/api/v1/instituciones?q=trebol')
    const { instituciones } = (await respuesta.json()) as {
      instituciones: { id: string; nombre: string; localidad: string; tipo: string }[]
    }
    const [{ id, nombre, localidad, tipo }] = instituciones as [(typeof instituciones)[number]]
    window.localStorage.setItem('en-comunidad:mi-red:v1', JSON.stringify([{ id: '7', nombre, localidad, tipo }]))
    return id
  })
  expect(id).toMatch(/^[0-9a-f-]{36}$/)
  await page.reload()
  await page.getByRole('button', { name: /^Mi red/ }).click()
  await expect(page.getByRole('dialog')).not.toContainText('No encontrada en el directorio')
  await expect(page.getByRole('dialog').getByRole('heading', { name: 'Club Social El Trébol' })).toBeVisible()
  await expect
    .poll(() => page.evaluate(() => window.localStorage.getItem('en-comunidad:mi-red:v1')))
    .toContain(id)
})

test('recorrido completo: buscar, agregar, recargar y descargar todos los contactos', async ({ page }) => {
  const pedidos: string[] = []
  page.on('request', (pedido) => pedidos.push(pedido.url()))
  await page.goto('/')
  await elegir(page, 'acacias', 'Centro de Salud Las Acacias')
  await page.getByRole('button', { name: 'Ver ficha' }).click()
  await page.getByRole('button', { name: 'Agregar a mi red' }).click()
  await page.reload()
  await page.getByRole('button', { name: /^Mi red/ }).click()

  await expect(page.getByRole('button', { name: 'Descargar Excel' })).toBeEnabled()
  expect(pedidos.filter((url) => LIBRERIA.test(url))).toEqual([])
  const esperada = page.waitForEvent('download')
  await page.getByRole('button', { name: 'Descargar Excel' }).click()
  const descarga = await esperada
  expect(descarga.suggestedFilename()).toMatch(/^mi-red-\d{4}-\d{2}-\d{2}\.xlsx$/)
  expect(pedidos.filter((url) => LIBRERIA.test(url))).toHaveLength(1)

  const [columnas = [], ...filas] = leerXlsx(await readFile(await descarga.path())).filas
  const elegidas = ['Tipo de dato', 'Dato', 'Vigencia', 'Vigente o descartado desde', 'Fuente', 'Fecha de la fuente', 'Enlace de la fuente']
  const vistas = filas.map((fila) => elegidas.map((c) => fila[columnas.indexOf(c)]))
  const sitio = ['Fuente del contacto y horarios', '', 'https://example.com/salita']
  const guia = ['Zona Derqui', '', '']
  expect(vistas).toEqual([
    ['Teléfono', '0230-400-0009', 'Confirmado', '2026-12-01', ...sitio],
    ['Teléfono', '0230-400-0019', 'Descartado', '', ...guia],
    ['Correo', 'salud.lasacacias@example.com', 'Por confirmar', '', ...guia],
    ['Horarios', 'Lunes a viernes de 8 a 16', 'Por confirmar', '', ...sitio],
    ['Horarios', 'Lunes a sábados de 7 a 13', 'Por confirmar', '', ...guia],
    ['Dirección según las fuentes', 'Calle Ficticia 900', 'Por confirmar', '', ...guia],
    ['Población destinataria', 'Todas las edades', 'Por confirmar', '', 'Sin informar', '', ''],
    ['Actividades', 'Consultorio y vacunación.', 'Por confirmar', '', ...guia],
    ['Fuente de la ficha', 'Fuente pública', '', '', 'Fuente pública', '', 'https://example.com/salud'],
    ['Fuente de la ficha', 'Zona Derqui', '', '', ...guia],
  ])
  const revision = columnas.indexOf('Revisión documental')
  expect(new Set(filas.map((fila) => fila[revision]))).toEqual(new Set(['2026-11-24']))
})

test('si no se puede bajar la librería del Excel, avisa y al reintentar descarga', async ({ page }) => {
  await page.goto('/')
  await elegir(page, 'acacias', 'Centro de Salud Las Acacias')
  await page.getByRole('button', { name: 'Ver ficha' }).click()
  await page.getByRole('button', { name: 'Agregar a mi red' }).click()
  await page.getByRole('button', { name: /^Mi red/ }).click()

  await page.route(LIBRERIA, (ruta) => ruta.abort())
  const boton = page.getByRole('button', { name: 'Descargar Excel' })
  await boton.click()
  const aviso = page.getByRole('alert')
  await expect(aviso).toContainText('No pudimos preparar el archivo')
  await esperarSinFaltas(page)

  await page.unroute(LIBRERIA)
  const esperada = page.waitForEvent('download')
  await boton.click()
  expect((await esperada).suggestedFilename()).toMatch(/\.xlsx$/)
  await expect(aviso).toBeHidden()
})

test('al imprimir sale solo la selección, completa y sin botones', async ({ page }) => {
  await page.goto('/')
  // Todas las de la demostración, para que ocupe varias páginas.
  await page.evaluate(async () => {
    const { instituciones } = (await (await fetch('/api/v1/instituciones')).json()) as { instituciones: object[] }
    window.localStorage.setItem('en-comunidad:mi-red:v1', JSON.stringify(instituciones.slice(0, 13)))
  })
  await page.reload()
  await page.getByRole('button', { name: /^Mi red/ }).click()
  await expect(page.getByRole('button', { name: 'Imprimir' })).toBeEnabled()
  await page.emulateMedia({ media: 'print' })
  await expect(page.getByText(/^Impreso el/)).toBeVisible()
  await expect(page.getByRole('button')).toHaveCount(0)
  await expect(page.getByRole('banner')).toBeHidden()
  const panel = page.getByRole('dialog')
  await expect(panel.getByRole('heading', { level: 3 })).toHaveCount(13)
  expect(await panel.evaluate((e) => e.scrollHeight - e.clientHeight)).toBe(0)
  const pdf = (await page.pdf({ format: 'A4' })).toString('latin1')
  expect(pdf.match(/\/Type \/Page\b/g)?.length).toBeGreaterThan(1)
})
