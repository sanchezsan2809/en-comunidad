import type { Page } from '@playwright/test'
import { esperarSinFaltas, expect, test } from './base'
import { completarIngreso, crearCuenta, ingresar, POR_QUE, SIN_CUENTA } from './cuenta'

/** Centro de Salud Las Acacias, abierta desde su propio punto de partida. */
async function abrirFicha(page: Page) {
  const buscador = page.getByRole('combobox', { name: 'Institución de partida' })
  await buscador.fill('acacias')
  await page.getByRole('option', { name: /Las Acacias/ }).click()
  await page.getByRole('button', { name: /ficha/i }).first().click()
  const ficha = page.getByRole('region', { name: 'Ficha del efector' })
  await expect(ficha.getByText('0230-400-0009')).toBeVisible()
  return ficha
}

async function completarFuente(page: Page) {
  await page.getByLabel('De dónde sale').selectOption('De un documento o un sitio')
  await page.getByLabel('Nombre del documento o sitio').fill('Guía ficticia 2026')
  await page.getByLabel('Fecha del documento (opcional)').fill('2026')
}

test('sin cuenta, proponer invita a ingresar', async ({ page }) => {
  await page.goto('/')
  await page.getByRole('button', { name: 'Proponer una institución' }).click()
  const dialogo = page.getByRole('dialog', { name: 'Proponer una institución' })
  await expect(dialogo).toContainText('hay que ingresar con una cuenta')
  await expect(dialogo.getByRole('textbox')).toHaveCount(0)
  await esperarSinFaltas(page)
  expect((await page.request.get('/api/v1/propuestas/mias')).status()).toBe(401)
})

test('se envían una corrección, un aviso y un alta, y «Mis propuestas» muestra su estado', async ({ page }) => {
  test.skip(SIN_CUENTA, POR_QUE)
  const cuenta = await crearCuenta(page)
  await page.goto('/')
  const ficha = await abrirFicha(page)
  const antes = await ficha.innerText()

  // El aviso empieza sin cuenta y sigue donde estaba al ingresar.
  await ficha.getByRole('button', { name: 'No funciona: 0230-400-0009' }).click()
  await page.getByRole('button', { name: 'Ingresar para continuar' }).click()
  await completarIngreso(page, cuenta)
  const aviso = page.getByRole('dialog', { name: 'Avisar que no funciona' })
  await expect(aviso.getByRole('button', { name: 'Avisar que no funciona' })).toBeFocused()
  await esperarSinFaltas(page)
  await aviso.getByRole('button', { name: 'Avisar que no funciona' }).click()
  await expect(aviso).toContainText('Todavía no se publicó')
  await esperarSinFaltas(page)
  await aviso.getByRole('button', { name: 'Listo' }).click()

  await ficha.getByRole('button', { name: 'Proponer una corrección' }).click()
  const correccion = page.getByRole('dialog', { name: 'Proponer una corrección' })
  await correccion.getByLabel('Qué querés corregir o agregar').selectOption('Teléfono')
  await correccion.getByLabel('Reemplaza a').selectOption('0230-400-0009')
  await correccion.getByLabel('Debería decir').fill('sin teléfono')
  await completarFuente(page)
  await esperarSinFaltas(page)
  await correccion.getByRole('button', { name: 'Enviar la propuesta' }).click()
  await expect(correccion.getByRole('alert')).toContainText('no parece un teléfono')
  await correccion.getByLabel('Debería decir').fill('0230-400-0099')
  await correccion.getByRole('button', { name: 'Enviar la propuesta' }).click()
  await expect(correccion).toContainText('Todavía no se publicó')
  await correccion.getByRole('button', { name: 'Listo' }).click()
  // Ingresar suma los acuerdos. Lo demás no cambió.
  const acuerdos = ficha.getByRole('region', { name: 'Acuerdos' })
  await expect(acuerdos).toContainText('No hay acuerdos registrados.')
  expect(await ficha.innerText()).toBe(`${antes}\n${await acuerdos.innerText()}`)

  await page.getByRole('button', { name: 'Proponer una institución' }).click()
  const alta = page.getByRole('dialog', { name: 'Proponer una institución' })
  await alta.getByLabel('Nombre de la institución').fill('Merendero Nuevo (ficticio)')
  await alta.getByLabel('Localidad').selectOption('Norte')
  await alta.getByLabel('Tipo').selectOption('Salud')
  await completarFuente(page)
  await esperarSinFaltas(page)
  await alta.getByRole('button', { name: 'Enviar la propuesta' }).click()
  await alta.getByRole('button', { name: 'Ver mis propuestas' }).click()

  await expect(page.getByRole('heading', { name: 'Mis propuestas' })).toBeFocused()
  await expect(page.getByRole('heading', { name: '3 propuestas' })).toBeVisible()
  await expect(page.getByRole('main').getByRole('heading', { level: 3 })).toHaveText([
    'Institución nueva',
    'Corrección: Teléfono',
    'Aviso: Teléfono',
  ])
  await expect(page.getByText('Pendiente de revisión')).toHaveCount(3)
  await esperarSinFaltas(page)
})

test('una corrección se completa y se envía con el teclado, y sobrevive a que venza la sesión', async ({ page, context }) => {
  test.skip(SIN_CUENTA, POR_QUE)
  const cuenta = await crearCuenta(page)
  await page.goto('/')
  await ingresar(page, cuenta)
  await expect(page.getByRole('dialog')).toBeHidden()
  const ficha = await abrirFicha(page)
  const abrir = ficha.getByRole('button', { name: 'Proponer una corrección' })
  await abrir.focus()
  await page.keyboard.press('Enter')
  await expect(page.getByLabel('Qué querés corregir o agregar')).toBeFocused()
  await page.keyboard.press('Escape')
  await expect(abrir).toBeFocused()
  await page.keyboard.press('Enter')

  await page.keyboard.type('Pob')
  await expect(page.getByLabel('Qué querés corregir o agregar')).toHaveValue('POBLACION')
  await page.keyboard.press('Tab')
  await page.keyboard.type('Nin')
  await page.keyboard.press('Tab')
  await page.keyboard.type('Niñez y adolescencia')
  await page.keyboard.press('Tab')
  await page.keyboard.type('De un')
  await page.keyboard.press('Tab')
  await page.keyboard.type('Guía ficticia')
  await context.clearCookies({ name: 'sesion' })
  await page.keyboard.press('Enter')
  await completarIngreso(page, cuenta)
  await expect(page.getByRole('dialog', { name: 'Ingresar' })).toBeHidden()
  await expect(page.getByLabel('Debería decir')).toHaveValue('Niñez y adolescencia')
  await page.getByRole('button', { name: 'Enviar la propuesta' }).press('Enter')
  await expect(page.getByRole('group', { name: 'Propuesta recibida' })).toBeFocused()
})
