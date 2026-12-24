import type { Institucion } from '../../api/cliente'
import type { Resultado } from '../../useDirectorio'

export type Ubicada = Institucion & { punto: NonNullable<Institucion['punto']> }

export interface Marca {
  institucion: Ubicada
  esOrigen: boolean
  esReferente: boolean
}

export const estaUbicada = (i: Institucion): i is Ubicada => i.punto !== null

/** Lo mismo que muestra el listado, más el punto de partida. Las sedes sin coordenadas quedan solo en el listado. */
export function marcasDe(resultado: Resultado | null): Marca[] {
  if (!resultado) {
    return []
  }
  const { red, efectores } = resultado
  const marcas = new Map<string, Marca>()
  const agregar = (institucion: Institucion, esReferente: boolean) => {
    if (estaUbicada(institucion)) {
      marcas.set(institucion.id, { institucion, esReferente, esOrigen: institucion.id === red?.origen?.id })
    }
  }
  efectores.forEach((e) => {
    agregar(e.institucion, false)
  })
  if (red) {
    if (red.origen) {
      agregar(red.origen, false)
    }
    for (const e of [...red.redEsencial.principales, ...red.redEsencial.otrasSedes]) {
      agregar(e.institucion, true)
    }
  }
  return [...marcas.values()]
}
