import type { Page } from '@playwright/test'
import { esperarSinFaltas, expect, test } from './base'
import { ADMIN, como, crearCuenta, type Cuenta, entrar, pedir, POR_QUE, publicarInstitucion, salir, SIN_CUENTA } from './cuenta'

test.skip(SIN_CUENTA, POR_QUE)

const seccion = (page: Page) => page.getByRole('region', { name: 'Acuerdos' })

/** Hace que una cuenta represente a una institución. */
async function representar(page: Page, cuenta: Cuenta, nombre: string) {
  await como(page, ADMIN, async () => {
    const { usuarios } = await pedir<{ usuarios: { id: string; correo: string }[] }>(page, 'GET', '/api/v1/usuarios')
    const { instituciones } = await pedir<{ instituciones: { id: string }[] }>(
      page,
      'GET',
      `/api/v1/instituciones?q=${encodeURIComponent(nombre)}`,
    )
    const id = usuarios.find((u) => u.correo === cuenta.correo)?.id ?? ''
    await pedir(page, 'PATCH', `/api/v1/usuarios/${id}`, { institucion: instituciones[0]?.id })
  })
}

async function abrirFicha(page: Page, nombre: string) {
  await page.goto('/')
  const campo = page.getByRole('combobox', { name: 'Institución de partida' })
  await campo.fill(nombre)
  await page.getByRole('option', { name: nombre }).click()
  await page.getByRole('button', { name: 'Ver ficha' }).first().click()
  await expect(page.getByRole('region', { name: 'Ficha del efector' })).toContainText(nombre)
}

async function completarConstancia(page: Page) {
  await seccion(page).getByLabel('Cargo de quien lo decidió').fill('Coordinación (ficticia)')
  await seccion(page).getByLabel('Por qué medio').selectOption('Nota')
  await seccion(page).getByLabel('Qué día lo decidió').fill('2026-12-01')
}

test('se carga con una cuenta, se confirma por constancia, se ve desde las dos fichas y en un recorrido, se renueva y se da de baja (RF-35)', async ({
  page,
}) => {
  test.slow()
  // La prueba del recorrido necesita que en las otras dos falte cargar la función.
  const localidad = 'Norte'
  const escolar = await crearCuenta(page)
  const autora = await crearCuenta(page, 'REVISION')
  const revisora = await crearCuenta(page, 'REVISION')
  const escuela = await publicarInstitucion(page, autora, revisora, {
    localidad,
    tipo: 'Educación secundaria - común - Estatal',
  })
  const centro = await publicarInstitucion(page, autora, revisora, { localidad, tipo: 'Salud' })
  await representar(page, escolar, escuela)

  // Sin cuenta no se ve nada.
  await abrirFicha(page, escuela)
  await expect(page.getByText('Contactos y fuentes cargados')).toBeAttached()
  await expect(seccion(page)).toBeHidden()

  await entrar(page, escolar)
  await expect(seccion(page)).toContainText('No hay acuerdos registrados.')
  await seccion(page).getByRole('button', { name: 'Cargar un acuerdo' }).click()
  await seccion(page).getByRole('combobox').fill(centro)
  await seccion(page).getByRole('option', { name: centro }).click()
  await seccion(page).getByLabel('Propósito').fill('Talleres (ficticio)')
  for (const nombre of [escuela, centro]) {
    const contacto = seccion(page).getByRole('group', { name: `Contacto en ${nombre}` })
    await contacto.getByLabel('Cargo').fill('Dirección')
    await contacto.getByLabel('Vía de contacto institucional').fill('0230-400-0100')
  }
  await seccion(page).getByRole('checkbox').check()
  await esperarSinFaltas(page)
  await seccion(page).getByRole('button', { name: 'Cargar el acuerdo' }).click()
  await expect(seccion(page).getByRole('heading', { name: 'Esperan conformidad' })).toBeVisible()
  await expect(seccion(page)).toContainText('Falta su conformidad')
  await esperarSinFaltas(page)
  await salir(page)
  await expect(seccion(page)).toBeHidden()

  // Desde la ficha de la otra parte, que no tiene cuenta.
  await abrirFicha(page, centro)
  await entrar(page, revisora)
  await seccion(page).getByRole('button', { name: `Registrar la conformidad de ${centro}` }).click()
  await completarConstancia(page)
  await esperarSinFaltas(page)
  await seccion(page).getByRole('button', { name: 'Registrar la conformidad', exact: true }).click()
  await expect(seccion(page).getByRole('heading', { name: 'Vigentes' })).toBeVisible()
  await expect(seccion(page)).toContainText('Confirmado por la institución')
  await expect(seccion(page)).toContainText('Confirmado por constancia')

  // El borrador del recorrido lo ve quien revisa. Propone y aprueba la función que hace aparecer al centro.
  await salir(page)
  const cobertura = (retira: boolean) => async () => {
    const { instituciones } = await pedir<{ instituciones: { id: string }[] }>(
      page,
      'GET',
      `/api/v1/instituciones?q=${encodeURIComponent(centro)}`,
    )
    return pedir<{ id: string; version: number }>(page, 'POST', '/api/v1/propuestas', {
      clase: 'COBERTURA',
      institucion: instituciones[0]?.id,
      cobertura: { funcion: 'salud-mental-y-consumos', localidades: retira ? [] : [localidad], retira },
      fuente: { clase: 'DOCUMENTO', nombre: 'Guía ficticia' },
    })
  }
  const aprobar = ({ id, version }: { id: string; version: number }, retira: boolean) =>
    como(page, revisora, () =>
      pedir(page, 'POST', `/api/v1/propuestas/${id}/aprobacion`, { version, ...(!retira && { vigencia: 'POR_CONFIRMAR' }) }),
    )
  await aprobar(await como(page, autora, cobertura(false)), false)

  await page.goto('/')
  await entrar(page, revisora)
  await page.getByRole('button', { name: 'Qué hacer ante una situación' }).click()
  await page.getByRole('combobox', { name: 'Escuela' }).fill(escuela)
  await page.getByRole('option', { name: escuela }).click()
  const situaciones = page.getByLabel('Situación')
  await situaciones.selectOption({ index: 1 })
  const organismo = page
    .getByRole('listitem')
    .filter({ has: page.getByRole('heading', { name: /^Contactar a un servicio de salud/ }) })
    .getByRole('listitem')
    .filter({ hasText: centro })
  await expect(organismo).toContainText('Tu escuela tiene un acuerdo vigente')
  await expect(organismo).toContainText('Talleres (ficticio)')
  await expect(page).toHaveURL('/?vista=recorrido')
  await esperarSinFaltas(page)
  await salir(page)

  // La escuela lo renueva: lo vigente no cambia hasta la segunda conformidad.
  await abrirFicha(page, escuela)
  await entrar(page, escolar)
  await seccion(page).getByRole('button', { name: /^Proponer un cambio o renovar/ }).click()
  await seccion(page).getByLabel('Propósito').fill('Otros talleres (ficticio)')
  await seccion(page).getByLabel('Vence el (opcional)').fill('2099-12-31')
  await seccion(page).getByRole('button', { name: 'Proponer el cambio' }).click()
  await expect(seccion(page)).toContainText('Hasta entonces vale lo de arriba')
  await expect(seccion(page)).toContainText('Talleres (ficticio)')
  await salir(page)

  await entrar(page, revisora)
  await seccion(page).getByRole('button', { name: `Registrar la conformidad de ${centro}` }).click()
  await completarConstancia(page)
  await seccion(page).getByRole('button', { name: 'Registrar la conformidad', exact: true }).click()
  await expect(seccion(page)).toContainText('31/12/2099')
  await expect(seccion(page)).toContainText('Versiones anteriores (1)')
  await seccion(page).getByRole('button', { name: /^Historial \(/ }).click()
  await expect(seccion(page)).toContainText('Se propuso un cambio (versión 2)')
  await esperarSinFaltas(page)
  await salir(page)

  await entrar(page, escolar)
  await seccion(page).getByRole('button', { name: /^Dar de baja \(/ }).click()
  await seccion(page).getByRole('checkbox', { name: 'Entiendo que no se puede deshacer' }).check()
  await esperarSinFaltas(page)
  await seccion(page).getByRole('button', { name: 'Dar de baja el acuerdo' }).click()
  await expect(seccion(page).getByRole('heading', { name: 'Terminados' })).toBeVisible()
  await expect(seccion(page).getByRole('button', { name: /^Proponer un cambio/ })).toBeHidden()
  await salir(page)

  // Con el territorio que dejó la prueba, la del recorrido ya no encontraría «falta cargar».
  await aprobar(await como(page, autora, cobertura(true)), true)
})
