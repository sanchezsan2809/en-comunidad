import { randomUUID } from 'node:crypto'
import type { Locator, Page } from '@playwright/test'
import { esperarSinFaltas, expect, test } from './base'
import { como, crearCuenta, type Cuenta, ingresar, pedir, POR_QUE, SIN_CUENTA } from './cuenta'

test.skip(SIN_CUENTA, POR_QUE)

interface Preparado {
  autora: Cuenta
  revisora: Cuenta
  nombre: string
}

/** Dos cuentas y una institución propias: publicar cambia la base, y así un recorrido no altera a otro. */
async function preparar(page: Page): Promise<Preparado> {
  const autora = await crearCuenta(page)
  const revisora = await crearCuenta(page, 'REVISION')
  const nombre = `Centro ${randomUUID().slice(0, 8)} (ficticio)`
  const alta = await como(page, autora, () =>
    pedir<{ id: string; version: number }>(page, 'POST', '/api/v1/propuestas', {
      clase: 'ALTA',
      alta: { nombre, localidad: 'Norte', tipo: 'Salud', datos: [{ campo: 'TELEFONO', valor: '0230-400-0100' }] },
      fuente: { clase: 'DOCUMENTO', nombre: 'Guía ficticia' },
    }),
  )
  await como(page, revisora, () =>
    pedir(page, 'POST', `/api/v1/propuestas/${alta.id}/aprobacion`, {
      version: alta.version,
      vigencia: 'POR_CONFIRMAR',
      contactoInstitucional: true,
    }),
  )
  return { autora, revisora, nombre }
}

async function entrar(page: Page, cuenta: Cuenta) {
  await ingresar(page, cuenta)
  await expect(page.getByRole('dialog')).toBeHidden()
}

async function salir(page: Page) {
  await page.getByRole('button', { name: 'Mi cuenta' }).click()
  await page.getByRole('button', { name: 'Cerrar sesión' }).click()
  await expect(page.getByRole('dialog')).toBeHidden()
}

async function abrirFicha(page: Page, nombre: string) {
  await page.getByRole('combobox', { name: 'Institución de partida' }).fill(nombre)
  await page.getByRole('option', { name: nombre }).click()
  await page.getByRole('button', { name: 'Ver ficha' }).click()
  return page.getByRole('region', { name: 'Ficha del efector' })
}

/** Envía una corrección del teléfono desde la ficha y cierra la sesión. */
async function proponer(page: Page, { autora, nombre }: Preparado) {
  await page.goto('/')
  await entrar(page, autora)
  const ficha = await abrirFicha(page, nombre)
  await ficha.getByRole('button', { name: 'Proponer una corrección' }).click()
  const dialogo = page.getByRole('dialog', { name: 'Proponer una corrección' })
  await dialogo.getByLabel('Qué querés corregir o agregar').selectOption('Teléfono')
  await dialogo.getByLabel('Reemplaza a').selectOption('0230-400-0100')
  await dialogo.getByLabel('Debería decir').fill('0230-400-0200')
  await dialogo.getByLabel('De dónde sale').selectOption('De un documento o un sitio')
  await dialogo.getByLabel('Nombre del documento o sitio').fill('Guía nueva (ficticia)')
  await dialogo.getByRole('button', { name: 'Enviar la propuesta' }).click()
  await dialogo.getByRole('button', { name: 'Listo' }).click()
  await salir(page)
}

async function abrirBandeja(page: Page, { revisora, nombre }: Preparado) {
  await entrar(page, revisora)
  await page.getByRole('button', { name: 'Mi cuenta' }).click()
  await page.getByRole('button', { name: 'Revisar propuestas' }).click()
  await expect(page.getByRole('heading', { name: 'Revisar propuestas' })).toBeFocused()
  return page.getByRole('listitem').filter({ has: page.getByRole('heading', { name: `Corrección: Teléfono · ${nombre}` }) })
}

async function verMisPropuestas(page: Page, { autora }: Preparado) {
  await salir(page)
  await entrar(page, autora)
  await page.getByRole('button', { name: 'Mi cuenta' }).click()
  await page.getByRole('button', { name: 'Mis propuestas' }).click()
  return page.getByRole('listitem').filter({ has: page.getByRole('heading', { name: 'Corrección: Teléfono' }) })
}

test('una corrección enviada con una cuenta se aprueba con otra y se publica con su historial', async ({ page }) => {
  const preparado = await preparar(page)
  await proponer(page, preparado)
  const propuesta = await abrirBandeja(page, preparado)
  await expect(propuesta).toContainText('0230-400-0100')
  await expect(propuesta).toContainText('0230-400-0200')
  await expect(propuesta).toContainText(preparado.autora.correo)

  // Con el teclado, de punta a punta.
  await propuesta.getByRole('button', { name: /^Aprobar:/ }).press('Enter')
  await esperarSinFaltas(page)
  await propuesta.getByLabel('Vigencia').focus()
  await page.keyboard.type('Conf')
  await page.keyboard.press('Tab')
  await page.keyboard.press('Space')
  await page.keyboard.press('Tab')
  await page.keyboard.press('Enter')
  await expect(page.getByText('Aprobaste la propuesta. El cambio ya está publicado.')).toBeVisible()
  await expect(page.getByRole('heading', { name: 'Revisar propuestas' })).toBeFocused()
  await expect(propuesta).toHaveCount(0)

  await page.getByRole('button', { name: 'Volver al directorio' }).click()
  // Sigue elegida como punto de partida, y la ficha ya trae lo publicado.
  await page.getByRole('button', { name: 'Ver ficha' }).click()
  const ficha = page.getByRole('region', { name: 'Ficha del efector' })
  await expect(ficha.getByRole('listitem').filter({ hasText: '0230-400-0200' }).first()).toContainText('Confirmado desde')
  await expect(ficha.getByRole('listitem').filter({ hasText: '0230-400-0100' }).first()).toContainText('Descartado desde')
  await ficha.getByRole('button', { name: 'Historial de cambios' }).click()
  const historial = ficha.getByRole('region', { name: 'Historial' })
  await expect(historial.getByRole('listitem')).toHaveCount(2)
  await expect(historial.getByRole('listitem').first()).toContainText(`Propuso: ${preparado.autora.correo}`)
  await expect(historial.getByRole('listitem').first()).toContainText(`Aprobó: ${preparado.revisora.correo} (revisión)`)
  await esperarSinFaltas(page)

  // Sin cuenta se ve el dato publicado, y no quién lo cambió.
  await salir(page)
  await expect(ficha.getByRole('button', { name: 'Historial de cambios' })).toBeHidden()
  await expect(ficha).toContainText('0230-400-0200')
})

test('un rechazo por datos de una persona borra lo propuesto y lo explica', async ({ page }) => {
  const preparado = await preparar(page)
  await proponer(page, preparado)
  const propuesta = await abrirBandeja(page, preparado)
  await propuesta.getByRole('button', { name: /^Rechazar:/ }).click()
  await propuesta.getByLabel('Motivo').selectOption('Contiene datos de una persona')
  await expect(propuesta).toContainText('No se puede deshacer')
  await esperarSinFaltas(page)
  await propuesta.getByRole('button', { name: 'Rechazar la propuesta' }).click()
  await expect(page.getByText('Rechazaste la propuesta. El directorio no cambió.')).toBeVisible()

  await verMisPropuestas(page, preparado)
  const mia = page.getByRole('listitem').filter({ hasText: 'Propuesta borrada' })
  await expect(mia).toContainText('Contiene datos de una persona')
  await expect(page.getByRole('main')).not.toContainText('0230-400-0200')
  await esperarSinFaltas(page)
})

test('se piden datos, quien la envió los completa y vuelve a la bandeja', async ({ page }) => {
  const preparado = await preparar(page)
  await proponer(page, preparado)
  const propuesta = await abrirBandeja(page, preparado)
  await propuesta.getByRole('button', { name: /^Pedir datos:/ }).click()
  await propuesta.getByLabel('Qué falta').fill('¿En qué página está?')
  await esperarSinFaltas(page)
  await propuesta.getByRole('button', { name: 'Enviar el pedido' }).click()
  await expect(page.getByText('Pediste datos.')).toBeVisible()
  await expect(propuesta).toHaveCount(0)

  const mia = await verMisPropuestas(page, preparado)
  await expect(mia).toContainText('¿En qué página está?')
  await mia.getByRole('button', { name: /^Completar los datos/ }).click()
  await mia.getByLabel(/Tu respuesta/).fill('En la 3')
  await esperarSinFaltas(page)
  await mia.getByRole('button', { name: 'Enviar la respuesta' }).click()
  await expect(mia).toContainText('Pendiente de revisión')

  await salir(page)
  await page.getByRole('button', { name: 'Volver al directorio' }).click()
  await expect(await abrirBandeja(page, preparado)).toContainText('En la 3')
})

test('una función se propone con una cuenta, se aprueba con otra y después se retira (RF-30)', async ({ page }) => {
  const preparado = await preparar(page)
  const { autora, revisora, nombre } = preparado
  await page.goto('/')
  await entrar(page, autora)
  const ficha = await abrirFicha(page, nombre)
  await expect(ficha).toContainText('Sin funciones informadas')

  const proponerCambio = async (completar: (dialogo: Locator) => Promise<void>) => {
    await ficha.getByRole('button', { name: 'Proponer un cambio de función' }).click()
    const dialogo = page.getByRole('dialog', { name: 'Proponer un cambio de función' })
    await dialogo.getByLabel('Función').selectOption('Servicio Local')
    await completar(dialogo)
    await dialogo.getByLabel('De dónde sale').selectOption('De un documento o un sitio')
    await dialogo.getByLabel('Nombre del documento o sitio').fill('Guía nueva (ficticia)')
    await esperarSinFaltas(page)
    await dialogo.getByRole('button', { name: 'Enviar la propuesta' }).click()
    await dialogo.getByRole('button', { name: 'Listo' }).click()
    await salir(page)
  }
  /** Aprueba lo único pendiente de esta institución y vuelve a su ficha. */
  const aprobar = async (comprobar: (propuesta: Locator) => Promise<void>) => {
    await entrar(page, revisora)
    await page.getByRole('button', { name: 'Mi cuenta' }).click()
    await page.getByRole('button', { name: 'Revisar propuestas' }).click()
    const propuesta = page
      .getByRole('listitem')
      .filter({ has: page.getByRole('heading', { name: `Cambio de función · ${nombre}` }) })
    await propuesta.getByRole('button', { name: /^Aprobar:/ }).click()
    await comprobar(propuesta)
    await esperarSinFaltas(page)
    await propuesta.getByRole('button', { name: 'Aprobar y publicar' }).click()
    await expect(page.getByText('Aprobaste la propuesta. El cambio ya está publicado.')).toBeVisible()
    await salir(page)
    await page.getByRole('button', { name: 'Volver al directorio' }).click()
    await page.getByRole('button', { name: 'Ver ficha' }).click()
  }
  const funcion = ficha.getByRole('listitem').filter({ hasText: 'Servicio Local' })

  await proponerCambio(async (dialogo) => {
    // Con el teclado: el atajo y después una localidad menos.
    await dialogo.getByRole('button', { name: 'Marcar las 3' }).press('Enter')
    await dialogo.getByRole('checkbox', { name: 'Sur' }).press('Space')
  })
  await aprobar(async (propuesta) => {
    await expect(propuesta).toContainText('No dice que cumpla esta función.')
    await expect(propuesta).toContainText('Centro, Norte')
    await propuesta.getByLabel('Vigencia').selectOption('Por confirmar: sale de un documento')
  })
  await expect(funcion).toContainText('Para: Centro, Norte')
  await expect(funcion).toContainText('Por confirmar')
  await esperarSinFaltas(page)

  await entrar(page, autora)
  await proponerCambio(async (dialogo) => {
    await expect(dialogo).toContainText('Ahora dice: Centro, Norte')
    await dialogo.getByLabel('Qué cambió').selectOption('Dejó de cumplir esta función')
  })
  await aprobar(async (propuesta) => {
    await expect(propuesta).toContainText('Deja de cumplirla')
    await expect(propuesta.getByLabel('Vigencia')).toBeHidden()
  })
  await expect(funcion).toContainText('Descartado desde')
})
