import { describe, expect, it } from 'vitest'
import { escribirBusqueda, leerBusqueda } from './busqueda'

describe('Búsqueda en la URL', () => {
  it.each([
    '',
    '?origen=6&alcance=radio&necesidad=SALUD',
    '?localidad=Del+Viso&tipo=Educaci%C3%B3n+primaria+-+Estatal&recursero=delviso&conPunto=false',
  ])('va y vuelve sin perder nada: %s', (search) => {
    expect(escribirBusqueda(leerBusqueda(search))).toBe(search)
  })

  it('ignora los parámetros vacíos y los que no conoce', () => {
    expect(leerBusqueda('?origen=&utm_source=x&tipo=Salud')).toEqual({ tipo: 'Salud' })
  })
})
