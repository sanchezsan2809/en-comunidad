import { useEffect, useRef, useState } from 'react'
import type { Catalogos, Institucion } from '../api/cliente'
import { descargar, excelDe } from '../excel'
import type { Guardada } from '../miRed'
import { hoy, textoDeDireccion, textoDeFecha } from '../textos'
import { useFichas } from '../useFichas'
import type { Entrada } from '../useMiRed'
import { DatosDeLaFicha } from './DatosDeLaFicha'

interface Props {
  entradas: Entrada[]
  catalogos: Catalogos | null
  /** Si ya se comparó con el directorio. Sin eso no se puede decir que una institución no está. */
  comparada: boolean
  fallo: boolean
  persiste: boolean
  aviso: string
  /** `null` si ahora no se puede abrir una ficha. */
  alVerFicha: ((institucion: Institucion) => void) | null
  alQuitar: (guardada: Guardada) => void
  alReintentar: () => void
  alCerrar: () => void
}

/** Panel con las instituciones guardadas. Se monta al abrirlo; el navegador devuelve el foco al cerrarlo. */
export function MiRed(props: Props) {
  const { entradas, catalogos, comparada, persiste, aviso, alVerFicha, alQuitar, alCerrar } = props
  const { fichas, completas, fallo: falloDeFichas, reintentar } = useFichas(
    entradas.flatMap((e) => (e.institucion ? [e.institucion] : [])),
  )
  const fallo = props.fallo || falloDeFichas
  // Nunca se descarga ni se imprime una selección a medias.
  const lista = comparada && completas
  const [descarga, setDescarga] = useState<'preparando' | 'fallo' | null>(null)
  const dialogo = useRef<HTMLDialogElement>(null)
  const cerrar = useRef<HTMLButtonElement>(null)
  const elementos = useRef<HTMLUListElement>(null)

  useEffect(() => {
    if (!dialogo.current?.open) {
      dialogo.current?.showModal()
    }
  }, [])

  const quitar = (guardada: Guardada, n: number) => {
    // El botón va a desaparecer: el foco pasa al de la institución vecina.
    const botones = elementos.current?.querySelectorAll<HTMLElement>('[data-quitar]')
    const vecino = botones?.[n + 1] ?? botones?.[n - 1] ?? cerrar.current
    vecino?.focus()
    alQuitar(guardada)
  }

  const descargarExcel = async () => {
    if (descarga === 'preparando') {
      return
    }
    setDescarga('preparando')
    const elegidas = entradas.map(({ guardada, institucion }) => ({
      guardada,
      ficha: (institucion && fichas.get(institucion.id)) ?? null,
    }))
    try {
      descargar(`mi-red-${hoy()}.xlsx`, await excelDe(elegidas, catalogos))
      setDescarga(null)
    } catch {
      setDescarga('fallo')
    }
  }

  return (
    <dialog ref={dialogo} className="mi-red" aria-labelledby="titulo-de-mi-red" onClose={alCerrar}>
      <div className="dialog-heading">
        <h2 id="titulo-de-mi-red">Mi red de articulación</h2>
        <button ref={cerrar} type="button" className="light-button" onClick={() => dialogo.current?.close()}>
          Cerrar
        </button>
      </div>
      <p className="small solo-impresion">
        Impreso el {textoDeFecha(hoy())}. Los datos «por confirmar» hay que comprobarlos con la institución antes de derivar.
      </p>
      <p className="small no-imprimir">
        En este navegador se guardan solo el nombre, la localidad y el tipo; los contactos se consultan cada vez. El archivo
        que descargues sí los incluye: cuidalo si la computadora es compartida.
      </p>
      <p className="solo-lectores" role="status">
        {aviso}
      </p>
      {!persiste && <SinGuardar />}
      {fallo && (
        <div className="aviso" role="alert">
          <p>
            No pudimos cargar todos los datos. Tu selección sigue guardada, pero todavía no se puede descargar ni imprimir. Si
            sigue fallando, recargá la página.
          </p>
          <button
            type="button"
            className="save-effector"
            onClick={() => {
              // El aviso desaparece si la consulta anda.
              cerrar.current?.focus()
              props.alReintentar()
              reintentar()
            }}
          >
            Volver a intentar
          </button>
        </div>
      )}
      {entradas.length === 0 && (
        <p className="empty">Todavía no hay instituciones. Abrí una ficha y elegí «Agregar a mi red».</p>
      )}
      {entradas.length > 0 && (
        <div className="popup-actions no-imprimir">
          <button type="button" className="save-effector" disabled={!lista} onClick={() => void descargarExcel()}>
            Descargar Excel
          </button>
          <button
            type="button"
            className="save-effector"
            disabled={!lista}
            onClick={() => {
              window.print()
            }}
          >
            Imprimir
          </button>
          {!lista && !fallo && <span className="small">Cargando contactos…</span>}
          {descarga === 'preparando' && <span className="small">Preparando el archivo…</span>}
        </div>
      )}
      {descarga === 'fallo' && (
        <p className="aviso no-imprimir" role="alert">
          No pudimos preparar el archivo. Revisá la conexión y volvé a tocar «Descargar Excel». Si sigue fallando, recargá la
          página.
        </p>
      )}
      <ul ref={elementos} className="elegidas">
        {entradas.map(({ guardada, institucion }, n) => {
          const ficha = institucion && fichas.get(institucion.id)
          return (
            <li key={JSON.stringify([guardada.id, guardada.nombre, guardada.localidad, guardada.tipo])}>
              <h3>{guardada.nombre}</h3>
              <span className="result-meta">
                {guardada.tipo} · {guardada.localidad}
              </span>
              {institucion && <span className="result-address">{textoDeDireccion(institucion)}</span>}
              {comparada && !institucion && (
                <span className="pending-badge">No la encontramos como la guardaste. Podés quitarla y buscarla de nuevo.</span>
              )}
              {ficha && <DatosDeLaFicha ficha={ficha} resumida />}
              <div className="popup-actions no-imprimir">
                {institucion && alVerFicha && (
                  <button
                    type="button"
                    className="save-effector"
                    aria-label={`Ver ficha de ${guardada.nombre}`}
                    onClick={() => {
                      dialogo.current?.close()
                      alVerFicha(institucion)
                    }}
                  >
                    Ver ficha
                  </button>
                )}
                <button
                  type="button"
                  className="save-effector"
                  data-quitar
                  aria-label={`Quitar ${guardada.nombre}`}
                  onClick={() => {
                    quitar(guardada, n)
                  }}
                >
                  Quitar
                </button>
              </div>
            </li>
          )
        })}
      </ul>
    </dialog>
  )
}

export function SinGuardar() {
  return (
    <p className="aviso no-imprimir">Tu navegador no permite guardar: la selección se pierde al cerrar o recargar la página.</p>
  )
}
