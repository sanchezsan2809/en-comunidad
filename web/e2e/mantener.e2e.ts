import type { Page } from '@playwright/test'
import { esperarSinFaltas, expect, test } from './base'
import { ADMIN, como, crearCuenta, entrar, pedir, POR_QUE, publicarInstitucion, salir, SIN_CUENTA } from './cuenta'

test.skip(SIN_CUENTA, POR_QUE)

const SITUACION = 'Consumo problemático de un estudiante'
const RUTA = '/api/v1/recorridos/versiones'
interface Version {
  id: string
  situacion: { version: number; estado: string }
}

const retirarPublicada = (page: Page) =>
  como(page, ADMIN, async () => {
    const { versiones } = await pedir<{ versiones: Version[] }>(page, 'GET', RUTA)
    for (const { id } of versiones.filter((v) => v.situacion.estado === 'PUBLICADO')) {
      await pedir(page, 'POST', `${RUTA}/${id}/retiro`)
    }
  })

// Si la prueba falla a la mitad, lo publicado cambiaría lo que ven las demás.
test.afterEach(async ({ browser, baseURL }) => {
  const page = await browser.newPage({ baseURL: baseURL ?? '' })
  await retirarPublicada(page)
  await page.close()
})

test('administración corrige un recorrido, lo publica, lo ve cualquiera y lo retira (RF-38)', async ({ page }) => {
  const autora = await crearCuenta(page, 'REVISION')
  const revisora = await crearCuenta(page, 'REVISION')
  const escuela = await publicarInstitucion(page, autora, revisora, {
    localidad: 'Norte',
    tipo: 'Educación secundaria - común - Estatal',
  })
  await page.goto('/')
  await entrar(page, ADMIN)
  await page.getByRole('button', { name: 'Mi cuenta' }).click()
  await page.getByRole('button', { name: 'Mantener recorridos' }).click()
  await expect(page.getByRole('heading', { name: 'Mantener recorridos' })).toBeFocused()
  await page.getByRole('button', { name: `Editar la versión 1 de ${SITUACION}` }).click()
  await page.getByRole('button', { name: 'Crear otra versión a partir de esta' }).click()
  await expect(page.getByText(/^Creaste la versión \d+, en borrador\.$/)).toBeVisible()
  const titulo = page.getByRole('heading', { name: new RegExp(`^${SITUACION}: versión`) })
  const numero = /\d+$/.exec(await titulo.innerText())?.[0] ?? ''

  // Con el teclado: se corrige el primer paso y el segundo pasa adelante.
  await page.getByRole('button', { name: 'Editar el paso 1', exact: true }).press('Enter')
  await page.getByLabel('Acción').fill('Escuchar con calma (ficticio)')
  await page.getByRole('button', { name: 'Subir el paso 2', exact: true }).press('Enter')
  await expect(page.getByRole('button', { name: 'Subir el paso 1', exact: true })).toBeFocused()
  await expect(page.getByRole('heading', { name: '2. Escuchar con calma (ficticio)' })).toBeVisible()
  await esperarSinFaltas(page)

  // Con algo sin guardar, el botón de volver del navegador pregunta.
  page.once('dialog', (dialogo) => void dialogo.dismiss())
  await page.evaluate(() => {
    window.history.back()
  })
  await expect(page).toHaveURL('/?vista=mantener')
  await expect(page.getByRole('heading', { name: '2. Escuchar con calma (ficticio)' })).toBeVisible()

  await page.getByRole('button', { name: 'Guardar el borrador' }).click()
  await expect(page.getByText('Guardaste el borrador.')).toBeVisible()
  await page.getByLabel('Comparar con').selectOption('Versión 1 (borrador)')
  await expect(page.getByRole('heading', { name: /: cambió/ })).toHaveCount(1)
  await expect(page.getByRole('heading', { name: /se movió/ })).toHaveCount(1)
  await esperarSinFaltas(page)

  await page.getByRole('button', { name: 'Revisar y publicar' }).click()
  await page.getByLabel('Cargo de quien lo validó').fill('Coordinación (ficticia)')
  await page.getByLabel('Qué día lo validó').fill('2026-12-30')
  await page.getByRole('checkbox', { name: /Revisé todo el contenido/ }).check()
  await esperarSinFaltas(page)
  await page.getByRole('button', { name: 'Publicar', exact: true }).click()
  await expect(page.getByText(`Publicaste la versión ${numero}.`)).toBeVisible()
  await expect(page.getByRole('button', { name: 'Guardar el borrador' })).toBeHidden()
  await expect(page).toHaveURL('/?vista=mantener')
  await salir(page)

  // Sin cuenta ya se consulta, y dice quién lo validó.
  await page.getByRole('button', { name: 'Volver al directorio' }).click()
  await page.getByRole('button', { name: 'Qué hacer ante una situación' }).click()
  await page.getByRole('combobox', { name: 'Escuela' }).fill(escuela)
  await page.getByRole('option', { name: escuela }).click()
  await page.getByLabel('Situación').selectOption(SITUACION)
  await expect(page.getByRole('heading', { name: 'Escuchar con calma (ficticio)' })).toBeVisible()
  await expect(page.getByText(`Lo validó: Coordinación (ficticia), el 30/12/2026. Versión ${numero}.`)).toBeVisible()
  await expect(page.getByText('no lo uses para actuar')).toBeHidden()

  await page.goto('/?vista=mantener')
  await entrar(page, ADMIN)
  await page.getByRole('button', { name: `Ver la versión ${numero} de ${SITUACION}` }).click()
  await page.getByRole('button', { name: 'Retirar', exact: true }).click()
  await page.getByRole('button', { name: 'Retirar la versión publicada' }).click()
  await expect(page.getByText(/La situación quedó sin recorrido público/)).toBeVisible()
  await salir(page)
  await page.goto('/?vista=recorrido')
  await expect(page.getByText('Todavía no hay recorridos publicados.')).toBeVisible()
})
