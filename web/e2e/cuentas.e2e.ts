import { randomUUID } from 'node:crypto'
import type { Page } from '@playwright/test'
import { esperarSinFaltas, expect, test } from './base'
import { ADMIN, cambiarClave, completarIngreso, ingresar, POR_QUE, SIN_CUENTA } from './cuenta'

test('salir del directorio mientras el mapa se acerca no produce errores', async ({ page }) => {
  await page.goto('/')
  await expect(page.locator('.sector-marker').first()).toBeVisible()
  await page.evaluate(async () => {
    const cuadro = () => new Promise(requestAnimationFrame)
    while (document.querySelector('.leaflet-zoom-anim')) {
      await cuadro()
    }
    document.querySelector<HTMLElement>('.leaflet-control-zoom-in')?.click()
    while (!document.querySelector('.leaflet-zoom-anim')) {
      await cuadro()
    }
    window.history.pushState(null, '', '/?vista=cuentas')
    window.dispatchEvent(new PopStateEvent('popstate'))
  })
  await expect(page.getByRole('heading', { name: 'Cuentas', exact: true })).toBeVisible()
  // La animación dura 250 ms. Si algo falla después, lo detecta `vigilar`.
  await page.waitForTimeout(600)
})

test.skip(SIN_CUENTA, POR_QUE)

/** Cada prueba usa su propia cuenta: así no dependen del orden ni de lo que dejó otra. */
const correoNuevo = () => `prueba-${randomUUID()}@example.com`

async function abrirCuentas(page: Page) {
  await page.goto('/')
  await ingresar(page, ADMIN)
  await page.getByRole('button', { name: 'Mi cuenta' }).click()
  await page.getByRole('button', { name: 'Gestionar cuentas' }).click()
  await expect(page.getByRole('heading', { name: 'Cuentas', exact: true })).toBeFocused()
}

async function crear(page: Page, correo: string) {
  await page.getByLabel('Correo').fill(correo)
  await page.getByRole('button', { name: 'Crear la cuenta' }).click()
  const clave = await page.getByRole('region', { name: 'Clave temporal' }).locator('code').textContent()
  return clave ?? ''
}

test('administración crea una cuenta de consulta, que no puede gestionar cuentas ni llamando a la API', async ({
  page,
  browser,
  baseURL,
}) => {
  await abrirCuentas(page)
  const correo = correoNuevo()
  const temporal = await crear(page, correo)
  await esperarSinFaltas(page)

  const otra = await browser.newContext({ baseURL: baseURL ?? '' })
  try {
    const suya = await otra.newPage()
    await suya.route(/openstreetmap/, (ruta) => ruta.abort())
    await suya.goto('/?vista=cuentas')
    await suya.getByRole('button', { name: 'Ingresar con una cuenta' }).click()
    await completarIngreso(suya, { correo, clave: temporal })
    await cambiarClave(suya, temporal, 'una frase bien larga')
    await expect(suya.getByText('Esta pantalla es solo para administración.')).toBeVisible()
    const respuesta = await suya.request.get('/api/v1/usuarios')
    expect(respuesta.status()).toBe(403)
    expect(await respuesta.json()).toMatchObject({ codigo: 'sin-permiso' })

    // Al desactivarla, su sesión deja de servir en el momento.
    await page.getByRole('button', { name: `Desactivar ${correo}` }).click()
    await expect(page.getByRole('button', { name: `Activar ${correo}`, exact: true })).toBeVisible()
    expect((await suya.request.get('/api/v1/usuarios')).status()).toBe(401)
  } finally {
    await otra.close()
  }
})

test('si la sesión vence con un formulario a medio completar, no se pierde lo escrito', async ({ page, context }) => {
  await abrirCuentas(page)
  const correo = correoNuevo()
  await page.getByLabel('Correo').fill(correo)
  await context.clearCookies({ name: 'sesion' })
  await page.getByRole('button', { name: 'Crear la cuenta' }).click()
  await expect(page.getByRole('dialog', { name: 'Ingresar' })).toContainText('Tu sesión venció')
  await esperarSinFaltas(page)
  await completarIngreso(page, ADMIN)
  await expect(page.getByRole('dialog')).toBeHidden()
  await expect(page.getByLabel('Correo')).toHaveValue(correo)
  await page.getByRole('button', { name: 'Crear la cuenta' }).click()
  await expect(page.getByRole('region', { name: 'Clave temporal' })).toContainText(correo)
})

test('se ingresa y se sale con el teclado, y el foco no se pierde', async ({ page }) => {
  await page.goto('/')
  const abrir = page.getByRole('button', { name: 'Ingresar', exact: true })
  await abrir.focus()
  await page.keyboard.press('Enter')
  await expect(page.getByRole('dialog', { name: 'Ingresar' }).getByLabel('Correo')).toBeFocused()
  await esperarSinFaltas(page)
  await page.keyboard.press('Escape')
  await expect(page.getByRole('dialog')).toBeHidden()
  await expect(abrir).toBeFocused()

  await ingresar(page, ADMIN)
  const cuenta = page.getByRole('button', { name: 'Mi cuenta' })
  await expect(cuenta).toBeFocused()
  await page.keyboard.press('Enter')
  await esperarSinFaltas(page)
  await page.getByRole('button', { name: 'Cerrar sesión' }).press('Enter')
  await expect(abrir).toBeFocused()
  expect((await page.request.get('/api/v1/usuarios')).status()).toBe(401)
})
