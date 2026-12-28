import { strFromU8, unzipSync } from 'fflate'

const ENTIDADES: Record<string, string> = { amp: '&', lt: '<', gt: '>', quot: '"', apos: "'" }

/** Solo para las pruebas: abre un .xlsx de una hoja. Falla si una celda con contenido no es texto. */
export function leerXlsx(archivo: ArrayBuffer | Uint8Array) {
  const partes = unzipSync(new Uint8Array(archivo))
  const parte = (ruta: string) => {
    const bytes = partes[ruta]
    if (!bytes) {
      throw new Error(`Falta ${ruta}`)
    }
    return strFromU8(bytes)
  }
  const textos = [...parte('xl/sharedStrings.xml').matchAll(/<t(?: [^>]*)?>(.*?)<\/t>/gs)].map(([, texto = '']) =>
    texto.replace(/&(\w+);/g, (_, nombre: string) => ENTIDADES[nombre] ?? ''),
  )
  const hoja = parte('xl/worksheets/sheet1.xml')
  const filas = [...hoja.matchAll(/<row [^>]*>(.*?)<\/row>/gs)].map(([, fila = '']) =>
    [...fila.matchAll(/<c ([^>]*?)(?:\/>|>(.*?)<\/c>)/gs)].map(([, atributos = '', contenido]) => {
      if (!contenido) {
        return ''
      }
      const texto = textos[Number(/^<v>(\d+)<\/v>$/.exec(contenido)?.[1])]
      if (!atributos.includes('t="s"') || texto === undefined) {
        throw new Error(`Esta celda no es texto: ${atributos} ${contenido}`)
      }
      return texto
    }),
  )
  return { filas, hoja, estilos: parte('xl/styles.xml') }
}
