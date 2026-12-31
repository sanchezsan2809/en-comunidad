import { describe, expect, it } from 'vitest'
import type { Dato, Ficha } from './api/cliente'
import { CEIBOS, ficha, MERENDERO, TREBOL } from './api-simulada'
import { type Elegida, excelDe } from './excel'
import { leerXlsx } from './leer-xlsx'

const abrir = async (...elegidas: Elegida[]) => leerXlsx(await (await excelDe(elegidas, null)).arrayBuffer())
const elegida = (f: Ficha): Elegida => ({ guardada: f.institucion, ficha: f })

const conTelefono = (cambios: Partial<Dato>, institucion = CEIBOS): Ficha => ({
  institucion,
  fuentes: [],
  revisada: null,
  coberturas: [],
  datos: [
    {
      campo: 'TELEFONO',
      fuentesDifieren: false,
      valores: [
        {
          id: 'd1',
          valor: '0230-400-0000',
          fuente: null,
          vigencia: { estado: 'POR_CONFIRMAR', desde: null },
          aclaracion: null,
          ...cambios,
        },
      ],
    },
  ],
})

describe('Excel de «Mi red»', () => {
  it('tiene las 14 columnas en todas las filas', async () => {
    const { filas } = await abrir(elegida(ficha(TREBOL)), { guardada: CEIBOS, ficha: null })
    expect(filas[0]).toEqual([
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
    ])
    expect(new Set(filas.map((f) => f.length))).toEqual(new Set([14]))
  })

  it('solo el encabezado va en negrita, y queda fijo. Cada columna tiene su ancho', async () => {
    const { hoja, estilos } = await abrir(elegida(ficha(TREBOL)))
    const fuentes = [...estilos.matchAll(/<font>.*?<\/font>/gs)].map(([fuente]) => fuente.includes('<b/>'))
    const formatos = [...(/<cellXfs.*<\/cellXfs>/s.exec(estilos)?.[0] ?? '').matchAll(/<xf ([^>]*)>/g)].map(([, a = '']) => a)
    const celdas = [...hoja.matchAll(/<c r="[A-N](\d+)" s="(\d+)"/g)].map(([, fila, estilo]) => {
      const formato = formatos[Number(estilo)] ?? ''
      // 49 es el formato «Texto».
      expect(formato).toContain('numFmtId="49"')
      return { encabezado: fila === '1', negrita: fuentes[Number(/fontId="(\d+)"/.exec(formato)?.[1] ?? 0)] }
    })
    expect(celdas).toHaveLength(9 * 14)
    expect(celdas.filter((c) => c.negrita !== c.encabezado)).toEqual([])
    expect(hoja).toMatch(/<pane [^>]*ySplit="1"[^>]*state="frozen"/)
    const anchos = [...hoja.matchAll(/<col [^>]*width="(\d+)"/g)].map(([, ancho]) => Number(ancho))
    expect(anchos).toHaveLength(14)
    expect(Math.min(...anchos)).toBeGreaterThanOrEqual(15)
  })

  it('tiene una fila por dato, con su vigencia, su fuente, su fecha y su aclaración', async () => {
    const comunes = ['Club El Trébol (ficticio)', 'Norte', 'Clubes de barrio', 'Calle Ficticia s/n', 'Por clasificar']
    const fila = (...resto: string[]) => [...comunes, ...resto, '2026-11-24']
    const difieren = 'Las fuentes informan distinto.'
    const sitio = ['Sitio ficticio', '', 'https://example.com/trebol']
    const guia = ['Guía ficticia', '2024', '']
    const { filas } = await abrir(elegida(ficha(TREBOL)))
    expect(filas.slice(1)).toEqual([
      fila('Función en la red', 'Servicio Local: Norte', 'Por confirmar', '', ...guia, ''),
      fila('Teléfono', '0230-400-0001', 'Descartado', '', ...guia, ''),
      fila('Teléfono', '0230-400-0002', 'Confirmado', '2026-12-01', ...sitio, ''),
      fila('Teléfono', '0230-400-0003', 'Por confirmar', '', 'Sin informar', '', '', 'Solo por la mañana.'),
      fila('Horarios', 'Lunes de 8 a 12', 'Por confirmar', '', ...guia, difieren),
      fila('Horarios', 'Martes de 9 a 13', 'Por confirmar', '', ...sitio, difieren),
      fila('Dirección según las fuentes', 'Calle Ficticia 700', 'Por confirmar', '', ...guia, difieren),
      fila('Fuente de la ficha', 'Sitio ficticio', '', '', ...sitio, ''),
    ])
  })

  it('una institución sin contactos y una que ya no está también figuran', async () => {
    const { filas } = await abrir(elegida(ficha(MERENDERO)), { guardada: CEIBOS, ficha: null })
    expect(filas.slice(1).map((f) => [f[0], f[6]])).toEqual([
      ['Merendero Solcito (ficticio)', 'Sin contactos publicados'],
      ['Escuela Los Ceibos (ficticia)', 'No encontrada en el directorio'],
    ])
  })

  it.each(['=1+1', '+54 230 400-0000', '-1', '@A1', '\t=1', '007', '1/12/2026', 'Ñandú & "Cía" <ficticia>;\n=1+1'])(
    '%j queda como texto, igual que en la ficha',
    async (texto) => {
      const { filas, hoja } = await abrir(
        elegida(conTelefono({ valor: texto, aclaracion: texto }, { ...CEIBOS, nombre: texto })),
      )
      expect([filas[1]?.[0], filas[1]?.[6], filas[1]?.[12]]).toEqual([texto, texto, texto])
      expect(hoja).not.toContain('<f')
    },
  )
})
