import { expect, it } from 'vitest'
import { institucion, MERENDERO, TREBOL } from './api-simulada'
import { aIso, textoDeDistancia, textoDeFecha, textoDeFuncionesVisibles, textoDeVigencia } from './textos'

it.each([
  [849, false, '0,8 km'],
  [849, true, '≈ 0,8 km'],
  [10713, false, '10,7 km'],
  [0, false, '0,0 km'],
])('muestra %i m (aproximada: %s) como %s', (distanciaMetros, distanciaAproximada, texto) => {
  expect(textoDeDistancia({ institucion: TREBOL, distanciaMetros, distanciaAproximada })).toBe(texto)
})

it('nunca inventa una distancia', () => {
  expect(textoDeDistancia({ institucion: MERENDERO, distanciaMetros: null, distanciaAproximada: false })).toBe(
    'Ubicación pendiente',
  )
})

it('muestra solo las funciones siempre visibles', () => {
  const funciones = [
    { codigo: 'cultura', nombre: 'Cultura', siempreVisible: true },
    { codigo: 'mediacion', nombre: 'Mediación', siempreVisible: false },
    { codigo: 'ninez', nombre: 'Niñez', siempreVisible: true },
  ]
  expect(textoDeFuncionesVisibles(institucion({ funciones }))).toBe('Cultura · Niñez')
  expect(textoDeFuncionesVisibles(MERENDERO)).toBe('')
})

it('una fecha conserva la precisión de la fuente', () => {
  expect(textoDeFecha('2026-12-01')).toBe('1/12/2026')
  expect(textoDeFecha('2024')).toBe('2024')
})

it.each([
  ['CONFIRMADO', '2026-12-01', 'Confirmado desde el 1/12/2026'],
  ['CONFIRMADO', '2024', 'Confirmado desde 2024'],
  ['DESCARTADO', null, 'Descartado · sin fecha'],
  ['POR_CONFIRMAR', null, 'Por confirmar'],
] as const)('%s con fecha %s se lee «%s»', (estado, desde, texto) => {
  expect(textoDeVigencia({ estado, desde })).toBe(texto)
})

it.each([
  ['30/12/2026', '2026-12-30'],
  ['5/2/2026', '2026-02-05'],
  ['2026', '2026'],
  ['', ''],
  ['ayer', 'ayer'],
])('manda la fecha «%s» como «%s»', (escrita, iso) => {
  expect(aIso(escrita)).toBe(iso)
})
