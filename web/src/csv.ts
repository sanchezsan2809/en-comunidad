import type { Catalogos, Ficha } from './api/cliente'
import type { Guardada } from './miRed'
import { NOMBRE_DE_CAMPO, NOMBRE_DE_ESTADO, SIN_CONTACTOS, textoDeDireccion, textoDeTematicas, tieneContactos } from './textos'

export interface Elegida {
  guardada: Guardada
  /** `null` si no está en el directorio. */
  ficha: Ficha | null
}

const COLUMNAS = [
  'Institución',
  'Localidad',
  'Tipo',
  'Dirección',
  'Temáticas para explorar',
  'Tipo de dato',
  'Dato',
  'Vigencia',
  'Vigente o descartado desde',
  'Fuente',
  'Fecha de la fuente',
  'Enlace de la fuente',
  'Aclaración',
  'Revisión documental',
]

/** Una fila por dato, para no mezclar contactos, fuentes y fechas en una celda. Excel en español separa con «;». */
export function csvDe(elegidas: readonly Elegida[], catalogos: Catalogos | null): string {
  const filas = [COLUMNAS, ...elegidas.flatMap((e) => filasDe(e, catalogos))]
  return `\ufeff${filas.map((fila) => `${fila.map(celda).join(';')}\r\n`).join('')}`
}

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
    ...datos.flatMap(({ campo, fuentesDifieren, valores }) =>
      valores.map(({ valor, vigencia, fuente, aclaracion }) =>
        fila(
          NOMBRE_DE_CAMPO[campo],
          // Con el rótulo adelante, Excel no toma un teléfono como número ni como fórmula: conserva el «+» y los ceros.
          `${NOMBRE_DE_CAMPO[campo]}: ${valor}`,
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
      fila('Fuente de la ficha', `Fuente de la ficha: ${f.nombre}`, '', '', f.nombre, f.fecha ?? '', f.enlace ?? '', ''),
    ),
  ]
}

/** Excel ejecuta como fórmula lo que empieza con estos caracteres, aunque esté entre comillas. */
function celda(valor: string): string {
  const seguro = /^[=+\-@\t\r\n]/.test(valor) ? `'${valor}` : valor
  return `"${seguro.replaceAll('"', '""')}"`
}

export function descargar(nombre: string, contenido: string) {
  const url = URL.createObjectURL(new Blob([contenido], { type: 'text/csv;charset=utf-8' }))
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
