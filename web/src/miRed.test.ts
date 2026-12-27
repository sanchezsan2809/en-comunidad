import { beforeEach, describe, expect, it, vi } from 'vitest'
import { CEIBOS, institucion, TREBOL } from './api-simulada'
import type * as Modulo from './miRed'

const CLAVE = 'en-comunidad:mi-red:v1'
const guardado = () => JSON.parse(window.localStorage.getItem(CLAVE) ?? 'null') as unknown
const resumen = ({ id, nombre, localidad, tipo }: typeof CEIBOS) => ({ id, nombre, localidad, tipo })

let m: typeof Modulo
beforeEach(async () => {
  vi.resetModules()
  m = await import('./miRed')
})

describe('Guardar', () => {
  it('guarda solo lo necesario para reconocer la ficha, nunca el resto', () => {
    m.agregar(CEIBOS)
    m.agregar(CEIBOS)
    expect(guardado()).toEqual([resumen(CEIBOS)])
    m.quitar(CEIBOS)
    expect(guardado()).toEqual([])
  })

  it.each(['no es JSON', '{}', 'null', '7'])('un contenido ilegible (%s) equivale a una selección vacía', (texto) => {
    window.localStorage.setItem(CLAVE, texto)
    expect(m.leerSeleccion()).toEqual({ guardadas: [], persiste: true })
  })

  it('descarta las entradas inválidas y conserva las válidas', () => {
    window.localStorage.setItem(
      CLAVE,
      JSON.stringify([3, null, { id: 7 }, { ...resumen(TREBOL), telefono: 'x' }, resumen(TREBOL)]),
    )
    expect(m.leerSeleccion().guardadas).toEqual([resumen(TREBOL)])
  })

  it('no borra lo que agregó otra pestaña, y se entera del cambio', () => {
    const avisar = vi.fn()
    const dejar = m.suscribir(avisar)
    m.leerSeleccion()
    window.localStorage.setItem(CLAVE, JSON.stringify([resumen(TREBOL)]))
    window.dispatchEvent(new StorageEvent('storage', { key: CLAVE }))
    window.dispatchEvent(new StorageEvent('storage', { key: 'otra' }))
    expect(avisar).toHaveBeenCalledTimes(1)
    m.agregar(CEIBOS)
    expect(guardado()).toEqual([resumen(TREBOL), resumen(CEIBOS)])
    dejar()
  })

  it('con el almacenamiento lleno sigue en memoria y vuelve a guardar cuando puede', () => {
    m.agregar(TREBOL)
    const lleno = vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new DOMException('lleno', 'QuotaExceededError')
    })
    m.agregar(CEIBOS)
    expect(m.leerSeleccion()).toEqual({ guardadas: [resumen(TREBOL), resumen(CEIBOS)], persiste: false })
    lleno.mockRestore()
    m.quitar(TREBOL)
    expect(m.leerSeleccion()).toEqual({ guardadas: [resumen(CEIBOS)], persiste: true })
  })

  it('con el almacenamiento bloqueado funciona sin guardar', () => {
    vi.spyOn(window, 'localStorage', 'get').mockImplementation(() => {
      throw new DOMException('bloqueado', 'SecurityError')
    })
    m.agregar(CEIBOS)
    expect(m.leerSeleccion()).toEqual({ guardadas: [resumen(CEIBOS)], persiste: false })
    expect(m.leerSeleccion()).toBe(m.leerSeleccion())
  })
})

describe('Reconocer', () => {
  const UUID = '0b7c6a52-0000-4000-8000-000000000006'

  it('el id de otra institución no alcanza: nunca se reemplaza una por otra', () => {
    const otra = institucion({ id: CEIBOS.id, nombre: 'Otra (ficticia)' })
    expect(m.buscarEn([otra], CEIBOS)).toBeNull()
    m.agregar(CEIBOS)
    m.actualizarIds([otra])
    expect(guardado()).toEqual([resumen(CEIBOS)])
  })

  it('si cambió el id y hay una sola igual, lo actualiza. También cuando pasa a UUID', () => {
    m.agregar(CEIBOS)
    m.actualizarIds([institucion({ id: CEIBOS.id, nombre: 'Otra (ficticia)' }), { ...CEIBOS, id: UUID }])
    expect(guardado()).toEqual([{ ...resumen(CEIBOS), id: UUID }])
  })

  it('con dos iguales y otro id no elige ninguna, pero con el mismo id sí', () => {
    const dos = [{ ...CEIBOS, id: '20' }, { ...CEIBOS, id: '21' }]
    expect(m.buscarEn(dos, CEIBOS)).toBeNull()
    expect(m.buscarEn(dos, { ...CEIBOS, id: '21' })).toBe(dos[1])
  })

  it('si la institución estaba guardada con el id viejo y con el nuevo, queda una vez', () => {
    m.agregar(CEIBOS)
    m.agregar({ ...CEIBOS, id: UUID })
    m.actualizarIds([{ ...CEIBOS, id: UUID }])
    expect(guardado()).toEqual([{ ...resumen(CEIBOS), id: UUID }])
  })

  it('si no hay nada que actualizar no vuelve a escribir', () => {
    m.agregar(CEIBOS)
    const escribir = vi.spyOn(Storage.prototype, 'setItem')
    m.actualizarIds([CEIBOS])
    expect(escribir).not.toHaveBeenCalled()
  })
})
