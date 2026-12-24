import { test as base, expect, type Page } from '@playwright/test'
import axe from 'axe-core'

const MOSAICO = `<svg xmlns="http://www.w3.org/2000/svg" width="256" height="256"><path fill="#ebeee9" stroke="#dde3dc" d="M0 0h256v256H0z"/></svg>`

/**
 * Reemplaza los mosaicos de OpenStreetMap, cuya política prohíbe el uso masivo, y corta cualquier otro pedido
 * a un sitio externo. Al terminar, falla si hubo uno o si la política de seguridad bloqueó algo.
 */
export const test = base.extend<{ vigilar: undefined }>({
  vigilar: [
    async ({ page, baseURL }, usar) => {
      const problemas: string[] = []
      page.on('pageerror', (error) => problemas.push(error.message))
      page.on('console', (mensaje) => {
        if (mensaje.text().includes('Content Security Policy')) {
          problemas.push(mensaje.text())
        }
      })
      await page.route(
        (url) => url.origin !== baseURL,
        (ruta) => {
          if (new URL(ruta.request().url()).hostname === 'tile.openstreetmap.org') {
            return ruta.fulfill({ contentType: 'image/svg+xml', body: MOSAICO })
          }
          problemas.push(`Pedido externo: ${ruta.request().url()}`)
          return ruta.abort()
        },
      )
      await usar(undefined)
      expect(problemas).toEqual([])
    },
    { auto: true },
  ],
})

/** A diferencia de las pruebas en jsdom, acá axe también mide el contraste. */
export async function esperarSinFaltas(page: Page) {
  await page.evaluate(axe.source)
  const faltas = await page.evaluate(async () => {
    const { violations } = await (window as unknown as { axe: typeof axe }).axe.run()
    return violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(' ')).join(', ')}`)
  })
  expect(faltas).toEqual([])
}

export { expect }
