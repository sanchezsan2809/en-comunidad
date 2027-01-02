import { useEffect, useRef, useState } from 'react'
import type { Institucion } from './api/cliente'
import { useBusqueda } from './busqueda'
import { AvisoSinDirectorio } from './componentes/AvisoSinDirectorio'
import { BusquedaInvalida } from './componentes/BusquedaInvalida'
import { Buscador } from './componentes/Buscador'
import { ConSesion } from './componentes/ConSesion'
import { DialogoDePropuesta } from './componentes/DialogoDePropuesta'
import { Emergencias } from './componentes/Emergencias'
import { Encabezado } from './componentes/Encabezado'
import { Ficha } from './componentes/Ficha'
import { Filtros } from './componentes/Filtros'
import type { Tema } from './componentes/FormularioDePropuesta'
import { SeccionDelMapa } from './componentes/mapa/SeccionDelMapa'
import { PantallaDeCuentas } from './componentes/PantallaDeCuentas'
import { PantallaDeMantenimiento } from './componentes/PantallaDeMantenimiento'
import { PantallaDePropuestas } from './componentes/PantallaDePropuestas'
import { PantallaDeRecorrido } from './componentes/PantallaDeRecorrido'
import { PantallaDeRevision } from './componentes/PantallaDeRevision'
import { Presentacion } from './componentes/Presentacion'
import { MiRed } from './componentes/MiRed'
import { PuntoDePartida } from './componentes/PuntoDePartida'
import { Referentes } from './componentes/Referentes'
import { Relevamiento } from './componentes/Relevamiento'
import { Resultados } from './componentes/Resultados'
import { esCelular, llevarA } from './desplazar'
import { agregar, type Guardada, quitar } from './miRed'
import { plural } from './textos'
import { useCatalogos } from './useCatalogos'
import { type Resultado, useDirectorio } from './useDirectorio'
import { useMiRed } from './useMiRed'
import { usePerimetros } from './usePerimetros'
import { useSituaciones } from './useSituaciones'

/** No hay a quién consultar: cambiar la búsqueda no ayuda, reintentar sí. */
const SIN_DIRECTORIO = ['sin-conexion', 'directorio-no-disponible']

export function App() {
  return (
    <ConSesion>
      <Paginas />
    </ConSesion>
  )
}

function Paginas() {
  const { busqueda, cambiar, limpiar } = useBusqueda()
  const { estado, reintentar: reintentarCatalogos } = useCatalogos()
  const { resultado, error, cargando, reintentar } = useDirectorio(busqueda)
  const perimetros = usePerimetros(resultado !== null)
  const [abierta, setAbierta] = useState<{ institucion: Institucion; en: Resultado } | null>(null)
  const miRed = useMiRed()
  const [miRedAbierta, setMiRedAbierta] = useState(false)
  const [avisoDeMiRed, setAvisoDeMiRed] = useState('')
  const [reinicios, setReinicios] = useState(0)
  const [propuesta, setPropuesta] = useState<Tema | null>(null)
  const [envios, setEnvios] = useState(0)
  const disponibles = useSituaciones()
  // En memoria, y solo hasta entrar al recorrido: la dirección no puede decir desde qué escuela se consulta.
  const [escuela, setEscuela] = useState<Institucion | null>(null)
  const tarjetaDeOrigen = useRef<HTMLDivElement>(null)
  const recienElegida = useRef<string | null>(null)
  const quienAbrio = useRef<Element | null>(null)

  const catalogos = estado.tipo === 'listo' ? estado.catalogos : null
  const origen = resultado?.red?.origen ?? null
  // La ficha pertenece al resultado en el que se abrió: con otra búsqueda se cierra sola.
  const ficha = abierta && abierta.en === resultado ? abierta.institucion : null

  const sinConexion = estado.tipo === 'error' ? estado.mensaje : error && SIN_DIRECTORIO.includes(error.codigo) ? error.message : null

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

  const quitarDeMiRed = (guardada: Guardada) => {
    quitar(guardada)
    setAvisoDeMiRed(`Quitamos ${guardada.nombre} de tu red.`)
  }

  const cambiarMiRed = (institucion: Institucion) => {
    if (miRed.incluye(institucion)) {
      quitarDeMiRed(institucion)
    } else {
      agregar(institucion)
      setAvisoDeMiRed(`Agregamos ${institucion.nombre} a tu red.`)
    }
  }

  const proponerAlta = (localidad?: string) => {
    setPropuesta({ clase: 'ALTA', ...(localidad && { localidad }) })
  }

  const hayRecorridos = disponibles.situaciones.length > 0
  const consultarRecorrido = () => {
    setAbierta(null)
    setEscuela(origen)
    cambiar({ vista: 'recorrido' })
  }

  const empezarDeNuevo = () => {
    setAbierta(null)
    setReinicios((n) => n + 1)
    limpiar()
  }

  return (
    <>
      <Encabezado
        guardadas={miRed.entradas.length}
        alAbrirMiRed={() => {
          setAvisoDeMiRed('')
          setMiRedAbierta(true)
        }}
        alVerTodo={empezarDeNuevo}
        alVerCuentas={() => {
          cambiar({ vista: 'cuentas' })
        }}
        alVerPropuestas={() => {
          cambiar({ vista: 'propuestas' })
        }}
        alRevisar={() => {
          cambiar({ vista: 'revision' })
        }}
        alMantener={() => {
          cambiar({ vista: 'mantener' })
        }}
      />
      {/* Con el panel abierto, lo de afuera no se anuncia: el aviso va adentro. */}
      <p className="solo-lectores" role="status">
        {!miRedAbierta && avisoDeMiRed}
      </p>
      {miRedAbierta && (
        <MiRed
          entradas={miRed.entradas}
          catalogos={catalogos}
          comparada={miRed.comparada}
          fallo={miRed.fallo}
          persiste={miRed.persiste}
          aviso={avisoDeMiRed}
          alVerFicha={resultado && !sinConexion && !busqueda.vista ? abrirFicha : null}
          alQuitar={quitarDeMiRed}
          alReintentar={miRed.reintentar}
          alCerrar={() => {
            setAvisoDeMiRed('')
            setMiRedAbierta(false)
          }}
        />
      )}
      {propuesta && (
        <DialogoDePropuesta
          tema={propuesta}
          catalogos={catalogos}
          alEnviar={() => {
            setEnvios((n) => n + 1)
          }}
          alVerPropuestas={() => {
            setPropuesta(null)
            cambiar({ vista: 'propuestas' })
          }}
          alCerrar={() => {
            setPropuesta(null)
          }}
        />
      )}
      {busqueda.vista === 'recorrido' ? (
        <PantallaDeRecorrido disponibles={disponibles} inicial={escuela} alProponer={setPropuesta} alVolver={empezarDeNuevo} />
      ) : busqueda.vista === 'revision' ? (
        <PantallaDeRevision
          catalogos={catalogos}
          alPublicar={() => {
            reintentar()
            reintentarCatalogos()
            miRed.reintentar()
          }}
          alVolver={() => {
            cambiar({ vista: undefined })
          }}
        />
      ) : busqueda.vista === 'propuestas' ? (
        <PantallaDePropuestas
          catalogos={catalogos}
          envios={envios}
          alProponer={() => {
            proponerAlta()
          }}
          alVolver={() => {
            cambiar({ vista: undefined })
          }}
        />
      ) : busqueda.vista === 'mantener' ? (
        <PantallaDeMantenimiento
          catalogos={catalogos}
          alPublicar={disponibles.reintentar}
          alVolver={() => {
            cambiar({ vista: undefined })
          }}
        />
      ) : busqueda.vista === 'cuentas' ? (
        <PantallaDeCuentas
          alVolver={() => {
            cambiar({ vista: undefined })
          }}
        />
      ) : (
        <main>
          <aside aria-label="Buscador de instituciones">
            <Presentacion alConsultarRecorrido={hayRecorridos ? consultarRecorrido : undefined} />
            {sinConexion && (
              <AvisoSinDirectorio
                mensaje={sinConexion}
                alReintentar={() => {
                  reintentarCatalogos()
                  reintentar()
                  miRed.reintentar()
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
                    enMiRed={miRed.incluye(ficha)}
                    persiste={miRed.persiste}
                    alCambiarMiRed={cambiarMiRed}
                    alCerrar={cerrarFicha}
                    alUsarComoOrigen={elegir}
                    alProponer={setPropuesta}
                    alConsultarRecorrido={hayRecorridos && ficha.id === origen?.id ? consultarRecorrido : undefined}
                  />
                )}
                <Resultados
                  resultado={resultado}
                  alAbrir={alTocar}
                  alProponer={() => {
                    proponerAlta()
                  }}
                />
              </div>
            )}
            {!sinConexion && catalogos && (
              <Relevamiento
                catalogos={catalogos}
                buscada={origen?.localidad ?? busqueda.localidad ?? ''}
                alProponer={proponerAlta}
              />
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
      )}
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
