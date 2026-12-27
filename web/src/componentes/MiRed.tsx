import { useEffect, useRef } from 'react'
import type { Institucion } from '../api/cliente'
import type { Guardada } from '../miRed'
import type { Entrada } from '../useMiRed'

interface Props {
  entradas: Entrada[]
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
  const { entradas, comparada, fallo, persiste, aviso, alVerFicha, alQuitar, alReintentar, alCerrar } = props
  const dialogo = useRef<HTMLDialogElement>(null)
  const cerrar = useRef<HTMLButtonElement>(null)
  const lista = useRef<HTMLUListElement>(null)

  useEffect(() => {
    if (!dialogo.current?.open) {
      dialogo.current?.showModal()
    }
  }, [])

  const quitar = (guardada: Guardada, n: number) => {
    // El botón va a desaparecer: el foco pasa al de la institución vecina.
    const botones = lista.current?.querySelectorAll<HTMLElement>('[data-quitar]')
    const vecino = botones?.[n + 1] ?? botones?.[n - 1] ?? cerrar.current
    vecino?.focus()
    alQuitar(guardada)
  }

  return (
    <dialog ref={dialogo} className="mi-red" aria-labelledby="titulo-de-mi-red" onClose={alCerrar}>
      <div className="dialog-heading">
        <h2 id="titulo-de-mi-red">Mi red de articulación</h2>
        <button ref={cerrar} type="button" className="light-button" onClick={() => dialogo.current?.close()}>
          Cerrar
        </button>
      </div>
      <p className="small">
        Se guarda solo en este navegador: nombre, localidad y tipo, sin contactos. En una computadora compartida,
        cualquiera que la use puede ver tu selección.
      </p>
      <p className="solo-lectores" role="status">
        {aviso}
      </p>
      {!persiste && <SinGuardar />}
      {fallo && (
        <div className="aviso" role="alert">
          <p>No pudimos consultar el directorio. Tu selección sigue guardada, pero ahora no se pueden abrir las fichas.</p>
          <button
            type="button"
            className="save-effector"
            onClick={() => {
              // El aviso desaparece si la consulta anda.
              cerrar.current?.focus()
              alReintentar()
            }}
          >
            Volver a intentar
          </button>
        </div>
      )}
      {entradas.length === 0 && (
        <p className="empty">Todavía no hay instituciones. Abrí una ficha y elegí «Agregar a mi red».</p>
      )}
      <ul ref={lista}>
        {entradas.map(({ guardada, institucion }, n) => (
          <li key={JSON.stringify([guardada.id, guardada.nombre, guardada.localidad, guardada.tipo])}>
            <strong>{guardada.nombre}</strong>
            <span className="result-meta">
              {guardada.tipo} · {guardada.localidad}
            </span>
            {comparada && !institucion && (
              <span className="pending-badge">No la encontramos como la guardaste. Podés quitarla y buscarla de nuevo.</span>
            )}
            <div className="popup-actions">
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
        ))}
      </ul>
    </dialog>
  )
}

export function SinGuardar() {
  return (
    <p className="aviso">Tu navegador no permite guardar: la selección se pierde al cerrar o recargar la página.</p>
  )
}
