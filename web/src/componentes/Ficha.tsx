import { useEffect, useRef } from 'react'
import type { Catalogos, Institucion } from '../api/cliente'
import { llevarA } from '../desplazar'
import {
  enlaceAlMapa,
  textoDeDireccion,
  textoDeFuncionesVisibles,
  textoDeGestion,
  textoDelPunto,
  textoDeTematicas,
} from '../textos'
import { useSesion } from '../sesion'
import { useFicha } from '../useFicha'
import { AcuerdosDeLaFicha } from './AcuerdosDeLaFicha'
import { Color } from './Color'
import { DatosDeLaFicha } from './DatosDeLaFicha'
import type { Tema } from './FormularioDePropuesta'
import { HistorialDeLaFicha } from './HistorialDeLaFicha'
import { SinGuardar } from './MiRed'

interface Props {
  institucion: Institucion
  catalogos: Catalogos | null
  esOrigen: boolean
  enMiRed: boolean
  /** `false` si el navegador no deja guardar la selección. */
  persiste: boolean
  alCambiarMiRed: (institucion: Institucion) => void
  alCerrar: () => void
  alUsarComoOrigen: (institucion: Institucion) => void
  alProponer: (tema: Tema) => void
  /** Si está, se puede consultar qué hacer ante una situación desde esta institución. */
  alConsultarRecorrido?: (() => void) | undefined
}

/** Abre con los datos que ya trajo el listado y completa el resto con otra consulta. */
export function Ficha(props: Props) {
  const { institucion, catalogos, esOrigen, enMiRed, persiste, alCambiarMiRed, alCerrar, alUsarComoOrigen, alProponer } = props
  const { alConsultarRecorrido } = props
  const seccion = useRef<HTMLElement>(null)
  const { ficha, cargando, reintentar } = useFicha(institucion.id)
  const { usuario } = useSesion()
  const revisa = usuario && usuario.rol !== 'CONSULTA' && !usuario.debeCambiarClave
  const mapa = enlaceAlMapa(institucion)
  const funciones = textoDeFuncionesVisibles(institucion)

  useEffect(() => {
    llevarA(seccion.current)
  }, [institucion.id])

  return (
    <section ref={seccion} className="detail-section" aria-label="Ficha del efector" tabIndex={-1}>
      <button type="button" className="light-button" onClick={alCerrar}>
        Cerrar ficha
      </button>
      <h3>{institucion.nombre}</h3>
      <div className="popup-category">
        <Color tipo={institucion.tipo} />
        {institucion.tipo} · {institucion.localidad}
      </div>
      <div className="detail-address">{textoDeDireccion(institucion)}</div>
      <dl className="facts">
        {institucion.alias.length > 0 && <Dato nombre="También conocida como" valor={institucion.alias.join(' · ')} />}
        <Dato nombre="Gestión" valor={textoDeGestion(institucion)} />
        {funciones && <Dato nombre="Servicio de articulación" valor={funciones} />}
        <Dato nombre="Temáticas para explorar" valor={textoDeTematicas(institucion, catalogos)} />
        <Dato nombre="Estado del punto" valor={textoDelPunto(institucion)} />
      </dl>
      <p className="small">Las temáticas no garantizan una prestación disponible.</p>
      <div className="popup-actions">
        <button
          type="button"
          className="save-effector"
          onClick={() => {
            alCambiarMiRed(institucion)
          }}
        >
          {enMiRed ? 'Quitar de mi red' : 'Agregar a mi red'}
        </button>
        {!esOrigen && (
          <button
            type="button"
            className="save-effector"
            onClick={() => {
              alUsarComoOrigen(institucion)
            }}
          >
            Usar como punto de partida
          </button>
        )}
        {alConsultarRecorrido && (
          <button type="button" className="save-effector" onClick={alConsultarRecorrido}>
            Qué hacer ante una situación
          </button>
        )}
        {mapa ? (
          <a target="_blank" rel="noopener" href={mapa}>
            Abrir en Google Maps ↗
          </a>
        ) : (
          <span className="pending-badge">Sin pin ni distancia hasta confirmar la sede</span>
        )}
      </div>
      {enMiRed && !persiste && <SinGuardar />}
      <p className="solo-lectores" role="status">
        {ficha && 'Contactos y fuentes cargados'}
      </p>
      {cargando && <p>Cargando contactos y fuentes…</p>}
      {ficha && (
        <>
          <DatosDeLaFicha
            ficha={ficha}
            alAvisar={(campo, { id, valor }) => {
              alProponer({ clase: 'AVISO', ficha, campo, dato: id, valor })
            }}
          />
          <div className="popup-actions">
            <button
              type="button"
              className="save-effector"
              onClick={() => {
                alProponer({ clase: 'CORRECCION', ficha })
              }}
            >
              Proponer una corrección
            </button>
            <button
              type="button"
              className="save-effector"
              onClick={() => {
                alProponer({ clase: 'COBERTURA', ficha })
              }}
            >
              Proponer un cambio de función
            </button>
          </div>
          {/* Con la cuenta en la clave: lo que dejó abierto una no lo encuentra la siguiente. */}
          {usuario && <AcuerdosDeLaFicha key={`${usuario.id} ${institucion.id}`} institucion={institucion} />}
          {revisa && <HistorialDeLaFicha key={institucion.id} institucion={institucion.id} />}
        </>
      )}
      {!cargando && !ficha && (
        <div className="aviso" role="alert">
          <p>
            <strong>No pudimos cargar los contactos ni las fuentes de esta institución.</strong>
          </p>
          <button
            type="button"
            className="save-effector"
            onClick={() => {
              reintentar()
              // El botón desaparece: sin esto, el foco se pierde.
              seccion.current?.focus({ preventScroll: true })
            }}
          >
            Volver a intentar
          </button>
        </div>
      )}
    </section>
  )
}

function Dato({ nombre, valor }: { nombre: string; valor: string }) {
  return (
    <div>
      <dt>{nombre}:</dt> <dd>{valor}</dd>
    </div>
  )
}
