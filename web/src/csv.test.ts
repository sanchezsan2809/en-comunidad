import { describe, expect, it } from 'vitest'
import type { Dato, Ficha } from './api/cliente'
import { CEIBOS, ficha, MERENDERO, TREBOL } from './api-simulada'
import { csvDe } from './csv'

const lineas = (...fichas: Ficha[]) =>
  csvDe(
    fichas.map((f) => ({ guardada: f.institucion, ficha: f })),
    null,
  ).split('\r\n')

const conTelefono = (cambios: Partial<Dato>, institucion = CEIBOS): Ficha => ({
  institucion,
  fuentes: [],
  revisada: null,
  datos: [
    {
      campo: 'TELEFONO',
      fuentesDifieren: false,
      valores: [
        { valor: '0230-400-0000', fuente: null, vigencia: { estado: 'POR_CONFIRMAR', desde: null }, aclaracion: null, ...cambios },
      ],
    },
  ],
})

describe('CSV de «Mi red»', () => {
  it('lleva BOM, «;», CRLF y todas las filas con las mismas columnas', () => {
    const csv = csvDe([{ guardada: TREBOL, ficha: ficha(TREBOL) }, { guardada: CEIBOS, ficha: null }], null)
    expect(csv.startsWith('\ufeff"Institución";"Localidad"')).toBe(true)
    const filas = csv.split('\r\n')
    expect(filas.pop()).toBe('')
    expect(new Set(filas.map((f) => f.split('";"').length))).toEqual(new Set([14]))
  })

  it('tiene una fila por dato, con su vigencia, su fuente, su fecha y su aclaración', () => {
    const comunes = '"Club El Trébol (ficticio)";"Norte";"Clubes de barrio";"Calle Ficticia s/n";"Por clasificar"'
    const fila = (resto: string) => `${comunes};${resto};"2026-11-24"`
    const difieren = 'Las fuentes informan distinto.'
    const sitio = 'https://example.com/trebol'
    expect(lineas(ficha(TREBOL)).slice(1, -1)).toEqual([
      fila('"Teléfono";"Teléfono: 0230-400-0001";"Descartado";"";"Guía ficticia";"2024";"";""'),
      fila(`"Teléfono";"Teléfono: 0230-400-0002";"Confirmado";"2026-12-01";"Sitio ficticio";"";"${sitio}";""`),
      fila('"Teléfono";"Teléfono: 0230-400-0003";"Por confirmar";"";"Sin informar";"";"";"Solo por la mañana."'),
      fila(`"Horarios";"Horarios: Lunes de 8 a 12";"Por confirmar";"";"Guía ficticia";"2024";"";"${difieren}"`),
      fila(`"Horarios";"Horarios: Martes de 9 a 13";"Por confirmar";"";"Sitio ficticio";"";"${sitio}";"${difieren}"`),
      fila(
        `"Dirección según las fuentes";"Dirección según las fuentes: Calle Ficticia 700";"Por confirmar";"";"Guía ficticia";"2024";"";"${difieren}"`,
      ),
      fila(`"Fuente de la ficha";"Fuente de la ficha: Sitio ficticio";"";"";"Sitio ficticio";"";"${sitio}";""`),
    ])
  })

  it('una institución sin contactos y una que ya no está también figuran', () => {
    const csv = csvDe([{ guardada: MERENDERO, ficha: ficha(MERENDERO) }, { guardada: CEIBOS, ficha: null }], null)
    expect(csv).toMatch(/"Merendero Solcito \(ficticio\)".*"Sin contactos publicados"/)
    expect(csv).toMatch(/"Escuela Los Ceibos \(ficticia\)".*"No encontrada en el directorio"/)
  })

  it('un teléfono con «+» se conserva y no puede leerse como fórmula', () => {
    expect(lineas(conTelefono({ valor: '+54 230 400-0000' }))[1]).toContain('"Teléfono: +54 230 400-0000"')
  })

  it.each(['=1+1', '+1', '-1', '@A1', '\t=1', '\r=1'])('neutraliza la fórmula %j en cualquier otra columna', (formula) => {
    const fila = csvDe(
      [{ guardada: CEIBOS, ficha: conTelefono({ aclaracion: formula }, { ...CEIBOS, nombre: formula }) }],
      null,
    )
    expect(fila).toContain(`"'${formula}";"Norte"`)
    expect(fila).toContain(`"'${formula}";""`)
  })

  it('escapa las comillas y conserva los saltos de línea dentro de la celda', () => {
    expect(csvDe([{ guardada: CEIBOS, ficha: conTelefono({ aclaracion: 'Decir "hola";\nluego esperar' }) }], null)).toContain(
      '"Decir ""hola"";\nluego esperar"',
    )
  })
})
