import type { Catalogos, Ficha } from './api/cliente'
import type { Guardada } from './miRed'
import { NOMBRE_DE_CAMPO, NOMBRE_DE_ESTADO, SIN_CONTACTOS, textoDeDireccion, textoDeTematicas, textoDeTerritorio, tieneContactos } from './textos'

export interface Elegida {
  guardada: Guardada
  /** `null` si no está en el directorio. */
  ficha: Ficha | null
}

/** Cada columna con su ancho, en caracteres. */
const COLUMNAS: [titulo: string, ancho: number][] = [
  ['Institución', 40],
  ['Localidad', 20],
  ['Tipo', 32],
  ['Dirección', 32],
  ['Temáticas para explorar', 40],
  ['Tipo de dato', 26],
  ['Dato', 48],
  ['Vigencia', 15],
  ['Vigente o descartado desde', 27],
  ['Fuente', 32],
  ['Fecha de la fuente', 19],
  ['Enlace de la fuente', 40],
  ['Aclaración', 48],
  ['Revisión documental', 21],
]

/**
 * Una fila por dato, para no mezclar contactos, fuentes y fechas en una celda.
 * La librería se descarga recién acá, así que sin conexión falla. Es la variante sin Web Workers: la CSP los bloquea.
 */
export async function excelDe(elegidas: readonly Elegida[], catalogos: Catalogos | null): Promise<Blob> {
  const { default: escribir } = await import('write-excel-file/universal-single-thread')
  const encabezado = COLUMNAS.map(([titulo]) => ({ ...celda(titulo), fontWeight: 'bold' as const }))
  const filas = elegidas.flatMap((e) => filasDe(e, catalogos)).map((fila) => fila.map(celda))
  return escribir([encabezado, ...filas], {
    sheet: 'Mi red',
    stickyRowsCount: 1,
    columns: COLUMNAS.map(([, width]) => ({ width })),
  }).toBlob()
}

/** Con el formato «Texto» (`@`), un «=1+1» sigue siendo texto aunque después se edite la celda. */
const celda = (value: string) => ({ value, type: String, format: '@' })

function filasDe({ guardada, ficha }: Elegida, catalogos: Catalogos | null): string[][] {
  if (!ficha) {
    const { nombre, localidad, tipo } = guardada
    return [[nombre, localidad, tipo, '', '', '', 'No encontrada en el directorio', '', '', '', '', '', '', '']]
  }
  const { institucion: i, datos, fuentes } = ficha
  const fila = (...propias: string[]) => [
    i.nombre,
    i.localidad,
    i.tipo,
    textoDeDireccion(i),
    textoDeTematicas(i, catalogos),
    ...propias,
    ficha.revisada ?? '',
  ]
  return [
    ...(tieneContactos(datos) ? [] : [fila('Contactos', SIN_CONTACTOS, '', '', '', '', '', '')]),
    ...ficha.coberturas.map(({ funcion, localidades, vigencia, fuente }) =>
      fila(
        'Función en la red',
        `${funcion.nombre}: ${textoDeTerritorio(localidades)}`,
        NOMBRE_DE_ESTADO[vigencia.estado],
        vigencia.desde ?? '',
        fuente?.nombre ?? 'Sin informar',
        fuente?.fecha ?? '',
        fuente?.enlace ?? '',
        '',
      ),
    ),
    ...datos.flatMap(({ campo, fuentesDifieren, valores }) =>
      valores.map(({ valor, vigencia, fuente, aclaracion }) =>
        fila(
          NOMBRE_DE_CAMPO[campo],
          valor,
          NOMBRE_DE_ESTADO[vigencia.estado],
          vigencia.desde ?? '',
          fuente?.nombre ?? 'Sin informar',
          fuente?.fecha ?? '',
          fuente?.enlace ?? '',
          [fuentesDifieren && 'Las fuentes informan distinto.', aclaracion].filter(Boolean).join(' '),
        ),
      ),
    ),
    ...fuentes.map((f) =>
      fila('Fuente de la ficha', f.nombre, '', '', f.nombre, f.fecha ?? '', f.enlace ?? '', ''),
    ),
  ]
}

export function descargar(nombre: string, contenido: Blob) {
  const url = URL.createObjectURL(contenido)
  const enlace = document.createElement('a')
  enlace.href = url
  enlace.download = nombre
  document.body.append(enlace)
  enlace.click()
  enlace.remove()
  // Algunos navegadores leen el archivo después del clic.
  setTimeout(() => {
    URL.revokeObjectURL(url)
  }, 10_000)
}
