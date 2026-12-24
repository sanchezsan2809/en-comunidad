import { useEffect, useRef, useState } from 'react'
import type { Institucion } from './api/cliente'
import { useBusqueda } from './busqueda'
import { AvisoSinDirectorio } from './componentes/AvisoSinDirectorio'
import { BusquedaInvalida } from './componentes/BusquedaInvalida'
import { Buscador } from './componentes/Buscador'
import { Emergencias } from './componentes/Emergencias'
import { Encabezado } from './componentes/Encabezado'
import { Ficha } from './componentes/Ficha'
import { Filtros } from './componentes/Filtros'
import { SeccionDelMapa } from './componentes/mapa/SeccionDelMapa'
import { Presentacion } from './componentes/Presentacion'
import { PuntoDePartida } from './componentes/PuntoDePartida'
import { Referentes } from './componentes/Referentes'
import { Resultados } from './componentes/Resultados'
import { esCelular, llevarA } from './desplazar'
import { plural } from './textos'
import { useCatalogos } from './useCatalogos'
import { type Resultado, useDirectorio } from './useDirectorio'
import { usePerimetros } from './usePerimetros'

export function App() {
  const { busqueda, cambiar, limpiar } = useBusqueda()
  const { estado, reintentar: reintentarCatalogos } = useCatalogos()
  const { resultado, error, cargando, reintentar } = useDirectorio(busqueda)
  const perimetros = usePerimetros(resultado !== null)
  const [abierta, setAbierta] = useState<{ institucion: Institucion; en: Resultado } | null>(null)
  const [reinicios, setReinicios] = useState(0)
  const tarjetaDeOrigen = useRef<HTMLDivElement>(null)
  const recienElegida = useRef<string | null>(null)
  const quienAbrio = useRef<Element | null>(null)

  const catalogos = estado.tipo === 'listo' ? estado.catalogos : null
  const origen = resultado?.red?.origen ?? null
  // La ficha pertenece al resultado en el que se abrió: con otra búsqueda se cierra sola.
  const ficha = abierta && abierta.en === resultado ? abierta.institucion : null

  const sinConexion = estado.tipo === 'error' ? estado.mensaje : error?.codigo === 'sin-conexion' ? error.message : null

  useEffect(() => {
    if (origen && recienElegida.current === origen.id) {
      recienElegida.current = null
      // En el celular los resultados quedan lejos del buscador: la vista baja hasta el punto de partida y su red.
      llevarA(tarjetaDeOrigen.current, esCelular())
    }
  }, [origen])

  const elegir = (institucion: Institucion) => {
    recienElegida.current = institucion.id
    cambiar({
      origen: institucion.id,
      localidad: undefined,
      ...(institucion.punto === null && { alcance: undefined }),
    })
  }

  const abrirFicha = (institucion: Institucion) => {
    if (resultado) {
      quienAbrio.current = document.activeElement
      setAbierta({ institucion, en: resultado })
    }
  }

  // En el listado general, tocar una institución la elige como punto de partida. Vale para la tarjeta y el marcador.
  const alTocar = resultado?.red ? abrirFicha : elegir

  const cerrarFicha = () => {
    setAbierta(null)
    if (quienAbrio.current instanceof HTMLElement) {
      quienAbrio.current.focus()
    }
  }

  const empezarDeNuevo = () => {
    setAbierta(null)
    setReinicios((n) => n + 1)
    limpiar()
  }

  return (
    <>
      <Encabezado alVerTodo={empezarDeNuevo} />
      <main>
        <aside aria-label="Buscador de instituciones">
          <Presentacion />
          {sinConexion && (
            <AvisoSinDirectorio
              mensaje={sinConexion}
              alReintentar={() => {
                reintentarCatalogos()
                reintentar()
              }}
            />
          )}
          {!sinConexion && error && (
            <BusquedaInvalida
              error={error}
              alVerSuLocalidad={() => {
                cambiar({ alcance: undefined })
              }}
              alEmpezarDeNuevo={empezarDeNuevo}
            />
          )}
          {estado.tipo !== 'error' && (
            <section className="controls" aria-label="Búsqueda y filtros">
              {/* La clave vuelve a escribir el nombre cuando cambia el origen, también al volver atrás. */}
              <Buscador
                key={`${String(reinicios)}-${origen?.id ?? ''}`}
                inicial={origen?.nombre ?? ''}
                alElegir={elegir}
              />
              {origen && <PuntoDePartida ref={tarjetaDeOrigen} institucion={origen} alVerFicha={abrirFicha} />}
              <Filtros busqueda={busqueda} origen={origen} catalogos={catalogos} alCambiar={cambiar} />
            </section>
          )}
          <Emergencias />
          <p className="solo-lectores" role="status">
            {resultado && !cargando && resumen(resultado)}
          </p>
          {!sinConexion && !error && !resultado && <p className="empty loading">Cargando instituciones…</p>}
          {!sinConexion && resultado && (
            <div className="answer" aria-busy={cargando}>
              {resultado.red && <Referentes red={resultado.red} alAbrir={abrirFicha} />}
              {ficha && (
                <Ficha
                  institucion={ficha}
                  catalogos={catalogos}
                  esOrigen={ficha.id === origen?.id}
                  alCerrar={cerrarFicha}
                  alUsarComoOrigen={elegir}
                />
              )}
              <Resultados resultado={resultado} alAbrir={alTocar} />
            </div>
          )}
        </aside>
        <SeccionDelMapa
          resultado={resultado}
          perimetros={perimetros}
          abierta={ficha}
          alAbrir={alTocar}
          alElegirLocalidad={(localidad) => {
            cambiar({ localidad, origen: undefined, alcance: undefined })
          }}
        />
      </main>
    </>
  )
}

function resumen({ red, efectores }: Resultado): string {
  if (!red) {
    return plural(efectores.length, 'institución', 'instituciones')
  }
  const referentes = red.redEsencial.principales.length + red.redEsencial.otrasSedes.length
  return `${plural(referentes, 'referente', 'referentes')} de articulación y ${plural(efectores.length, 'otro efector', 'otros efectores')}`
}
