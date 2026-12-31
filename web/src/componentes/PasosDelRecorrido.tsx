import type { Acuerdo, Recorrido } from '../api/cliente'
import { textoDeFecha, textoDePregunta } from '../textos'
import { TextoDeFuente } from './DatosDeLaFicha'
import type { Tema } from './FormularioDePropuesta'
import { OrganismosDelPaso } from './OrganismosDelPaso'

interface Props {
  recorrido: Recorrido
  /** La de la escuela. */
  localidad: string
  escuela: string
  /** Los de la escuela, si se pueden ver. */
  acuerdos: Acuerdo[]
  cargando: boolean
  alProponer: (tema: Tema) => void
  alReconsultar: () => void
}

export function PasosDelRecorrido({ recorrido, localidad, escuela, acuerdos, cargando, alProponer, alReconsultar }: Props) {
  const { situacion, fuente, validadoPor, validado, cuidados, pasos } = recorrido
  return (
    <section className="answer" aria-label="Pasos" aria-busy={cargando}>
      {situacion.estado !== 'PUBLICADO' && (
        <p className="aviso">
          <strong>Borrador.</strong> Falta que el Programa lo valide: no lo uses para actuar.
        </p>
      )}
      <h2>En todo momento</h2>
      <ul>
        {cuidados.map((c) => (
          <li key={c.texto}>
            {c.texto} <span className="pagina">p. {c.pagina} de la guía</span>
          </li>
        ))}
      </ul>
      <h2>Pasos</h2>
      <p className="small">El orden es orientativo: algunos pasos pueden ir a la vez o cambiar según lo que pase.</p>
      <ol className="pasos">
        {pasos.map(({ orden, accion, pagina, condicion, dependeDe, tenerAMano, resolucion }) => (
          <li key={orden}>
            <h3>{accion}</h3>
            <span className="pagina">p. {pagina} de la guía</span>
            {dependeDe.map((pregunta) => (
              <p key={pregunta} className="pending-badge">
                {textoDePregunta(pregunta, condicion)}
              </p>
            ))}
            {tenerAMano.length > 0 && (
              <>
                <h4>Antes de llamar, tené a mano</h4>
                <ul>
                  {tenerAMano.map((t) => (
                    <li key={t}>{t}</li>
                  ))}
                </ul>
                <p className="small">Es para la conversación: no se carga en la aplicación.</p>
              </>
            )}
            {resolucion && (
              <OrganismosDelPaso
                resolucion={resolucion}
                localidad={localidad}
                escuela={escuela}
                acuerdos={acuerdos}
                alProponer={alProponer}
                alReconsultar={alReconsultar}
              />
            )}
          </li>
        ))}
      </ol>
      <h2>De dónde sale</h2>
      <p>
        <TextoDeFuente fuente={fuente} />
      </p>
      <p>
        {validadoPor && validado
          ? `Lo validó: ${validadoPor}, el ${textoDeFecha(validado)}.`
          : 'Todavía no lo validó nadie.'}{' '}
        Versión {situacion.version}.
      </p>
    </section>
  )
}
