import type { Page } from '@playwright/test'
import { esperarSinFaltas, expect, test } from './base'
import { como, crearCuenta, type Cuenta, entrar, pedir, POR_QUE, publicarInstitucion, salir, SIN_CUENTA } from './cuenta'

test.skip(SIN_CUENTA, POR_QUE)

const FUNCION = 'Salud mental y consumos'
const pantalla = (page: Page) => page.getByRole('heading', { name: 'Qué hacer ante una situación' })
const pasoDeSalud = (page: Page) =>
  page.getByRole('listitem').filter({ has: page.getByRole('heading', { name: /^Contactar a un servicio de salud/ }) })

/** Con el teclado, de punta a punta. */
async function consultar(page: Page, escuela: string) {
  await page.getByRole('button', { name: 'Qué hacer ante una situación' }).press('Enter')
  await expect(pantalla(page)).toBeFocused()
  const campo = page.getByRole('combobox', { name: 'Escuela' })
  await campo.focus()
  await page.keyboard.type(escuela)
  await expect(page.getByRole('option', { name: escuela })).toBeVisible()
  await page.keyboard.press('ArrowDown')
  await page.keyboard.press('Enter')
  await expect(campo).toBeFocused()
  await page.getByLabel('Situación').focus()
  await page.keyboard.type('Consumo')
  await expect(pasoDeSalud(page)).toBeVisible()
}

/** Con el territorio que dejó la prueba, la próxima corrida ya no encontraría «falta cargar». */
async function retirar(page: Page, autora: Cuenta, revisora: Cuenta, nombre: string) {
  const propuesta = await como(page, autora, async () => {
    const { instituciones } = await pedir<{ instituciones: { id: string }[] }>(
      page,
      'GET',
      `/api/v1/instituciones?q=${encodeURIComponent(nombre)}`,
    )
    return pedir<{ id: string; version: number }>(page, 'POST', '/api/v1/propuestas', {
      clase: 'COBERTURA',
      institucion: instituciones[0]?.id,
      cobertura: { funcion: 'salud-mental-y-consumos', localidades: [], retira: true },
      fuente: { clase: 'DOCUMENTO', nombre: 'Guía ficticia' },
    })
  })
  await como(page, revisora, () =>
    pedir(page, 'POST', `/api/v1/propuestas/${propuesta.id}/aprobacion`, { version: propuesta.version }),
  )
}

test('se consulta un recorrido, se propone el organismo que falta y, aprobado, aparece con su contacto (RF-31 a RF-34)', async ({
  page,
}, { project }) => {
  // Lo publicado lo ven las dos corridas: cada una usa su localidad.
  const localidad = project.name === 'celular' ? 'Sur' : 'Centro'
  const autora = await crearCuenta(page, 'REVISION')
  const revisora = await crearCuenta(page, 'REVISION')
  const escuela = await publicarInstitucion(page, autora, revisora, {
    localidad,
    tipo: 'Educación secundaria - común - Estatal',
  })
  const centro = await publicarInstitucion(page, autora, revisora, { localidad, tipo: 'Salud' })

  await page.goto('/')
  await entrar(page, autora)
  await consultar(page, escuela)
  await expect(page.getByText('no lo uses para actuar')).toBeVisible()
  await expect(page.getByText('Solo si es menor de 18 años')).toBeVisible()
  await page.getByRole('radio', { name: 'No lo sé' }).first().focus()
  await page.keyboard.press('ArrowLeft')
  await expect(page.getByRole('radio', { name: '18 o más' })).toBeChecked()
  await expect(page.getByRole('heading', { name: /Servicio Local/ })).toBeHidden()
  await expect(pasoDeSalud(page)).toContainText(`Falta cargar quién cumple la función ${FUNCION} para ${localidad}`)
  await esperarSinFaltas(page)

  // Nada de lo elegido queda en el navegador.
  await expect(page).toHaveURL('/?vista=recorrido')
  const guardado = () => page.evaluate(() => [window.history.state as unknown, localStorage.length, sessionStorage.length])
  expect(await guardado()).toEqual([null, 0, 0])

  await pasoDeSalud(page).getByRole('button', { name: `Proponer quién la cumple: ${FUNCION}` }).click()
  await pasoDeSalud(page).getByRole('combobox').fill(centro)
  await pasoDeSalud(page).getByRole('option', { name: centro }).click()
  const dialogo = page.getByRole('dialog', { name: 'Proponer un cambio de función' })
  await expect(dialogo.getByLabel('Función')).toHaveValue('salud-mental-y-consumos')
  await dialogo.getByRole('checkbox', { name: localidad }).check()
  await dialogo.getByLabel('De dónde sale').selectOption('De un documento o un sitio')
  await dialogo.getByLabel('Nombre del documento o sitio').fill('Guía nueva (ficticia)')
  await esperarSinFaltas(page)
  await dialogo.getByRole('button', { name: 'Enviar la propuesta' }).click()
  await dialogo.getByRole('button', { name: 'Listo' }).click()
  await salir(page)
  // Sin cuenta, el borrador deja de verse.
  await expect(page.getByText('Todavía no hay recorridos publicados.')).toBeVisible()
  await expect(pasoDeSalud(page)).toBeHidden()

  await entrar(page, revisora)
  await page.getByRole('button', { name: 'Mi cuenta' }).click()
  await page.getByRole('button', { name: 'Revisar propuestas' }).click()
  const propuesta = page
    .getByRole('listitem')
    .filter({ has: page.getByRole('heading', { name: `Cambio de función · ${centro}` }) })
  await expect(propuesta).not.toContainText(escuela)
  await propuesta.getByRole('button', { name: /^Aprobar:/ }).click()
  await propuesta.getByLabel('Vigencia').selectOption('Por confirmar: sale de un documento')
  await propuesta.getByRole('button', { name: 'Aprobar y publicar' }).click()
  await expect(page.getByText('Aprobaste la propuesta. El cambio ya está publicado.')).toBeVisible()

  await page.getByRole('button', { name: 'Volver al directorio' }).click()
  await consultar(page, escuela)
  await expect(pasoDeSalud(page)).toContainText(`${FUNCION} para ${localidad}:`)
  await pasoDeSalud(page).getByRole('button', { name: `Ver contacto de ${centro}` }).press('Enter')
  await expect(pasoDeSalud(page)).toContainText('0230-400-0100')
  await esperarSinFaltas(page)

  // Al recargar se empieza de nuevo.
  await page.reload()
  await expect(page.getByRole('combobox', { name: 'Escuela' })).toHaveValue('')
  await expect(page.getByLabel('Situación')).toHaveValue('')
  await salir(page)
  await retirar(page, autora, revisora, centro)
})
