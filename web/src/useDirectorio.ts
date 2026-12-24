import { useCallback, useEffect, useState } from 'react'
import {
  type CodigoDeNecesidad,
  type Efector,
  ErrorDeApi,
  fueCancelada,
  pedir,
  type Red,
} from './api/cliente'
import { type Busqueda, escribirBusqueda, leerBusqueda } from './busqueda'

export interface Resultado {
  busqueda: Busqueda
  /** `null` en el listado general, que no tiene red esencial. */
  red: Red | null
  efectores: Efector[]
}

interface Respuesta {
  pedido: string
  resultado: Resultado | null
  error: ErrorDeApi | null
}

/** Consulta la API cada vez que cambia la búsqueda. Mientras tanto conserva el resultado anterior. */
export function useDirectorio(busqueda: Busqueda) {
  const [respuesta, setRespuesta] = useState<Respuesta>({ pedido: '', resultado: null, error: null })
  const [intento, setIntento] = useState(0)
  const search = escribirBusqueda(busqueda)
  const pedido = `${String(intento)}${search}`

  useEffect(() => {
    const control = new AbortController()
    consultar(leerBusqueda(search), control.signal).then(
      (resultado) => {
        setRespuesta({ pedido, resultado, error: null })
      },
      (error: unknown) => {
        if (!fueCancelada(error)) {
          setRespuesta({
            pedido,
            resultado: null,
            error: error instanceof ErrorDeApi ? error : new ErrorDeApi('inesperado', 'Algo falló al buscar.'),
          })
        }
      },
    )
    return () => {
      control.abort()
    }
  }, [pedido, search])

  const reintentar = useCallback(() => {
    setIntento((n) => n + 1)
  }, [])

  return { resultado: respuesta.resultado, error: respuesta.error, cargando: respuesta.pedido !== pedido, reintentar }
}

async function consultar(busqueda: Busqueda, senal: AbortSignal): Promise<Resultado> {
  const { origen, localidad, tipo, recursero } = busqueda
  // La API valida contra el catálogo. Estos dos se revisan acá porque no siempre se le envían.
  const alcance = unoDe(busqueda.alcance, ['localidad', 'radio'])
  const conPunto = unoDe(busqueda.conPunto, ['true', 'false'])
  const necesidad = busqueda.necesidad as CodigoDeNecesidad | undefined
  const filtros = { tipo, necesidad, recursero }

  if (origen) {
    const red = await pedir('/api/v1/instituciones/{id}/red', {
      ruta: { id: origen },
      consulta: { ...filtros, alcance },
      senal,
    })
    return { busqueda, red, efectores: segunPunto(red.efectores, conPunto) }
  }
  if (localidad || recursero) {
    const red = await pedir('/api/v1/red', { consulta: { ...filtros, localidad }, senal })
    return { busqueda, red, efectores: segunPunto(red.efectores, conPunto) }
  }
  const { instituciones } = await pedir('/api/v1/instituciones', {
    consulta: { ...filtros, conPunto: conPunto && conPunto === 'true' },
    senal,
  })
  return {
    busqueda,
    red: null,
    efectores: instituciones.map((institucion) => ({
      institucion,
      distanciaMetros: null,
      distanciaAproximada: false,
    })),
  }
}

/** Las rutas de red no filtran por punto. Se aplica solo a los efectores: la red esencial se ve completa (RF-07). */
function segunPunto(efectores: Efector[], conPunto: 'true' | 'false' | undefined): Efector[] {
  return conPunto ? efectores.filter((e) => (e.institucion.punto !== null) === (conPunto === 'true')) : efectores
}

function unoDe<T extends string>(valor: string | undefined, validos: readonly T[]): T | undefined {
  const encontrado = validos.find((v) => v === valor)
  if (valor && !encontrado) {
    throw new ErrorDeApi('parametro-invalido', `"${valor}" no es un valor posible.`)
  }
  return encontrado
}
