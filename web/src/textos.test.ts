import { expect, it } from 'vitest'
import { MERENDERO, TREBOL } from './api-simulada'
import { textoDeDistancia } from './textos'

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
