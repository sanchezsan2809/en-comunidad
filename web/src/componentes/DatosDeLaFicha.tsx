import type { Cobertura, Dato, Ficha, Fuente, GrupoDeDatos } from '../api/cliente'
import { type Campo, esDeContacto, NOMBRE_DE_CAMPO, SIN_CONTACTOS, textoDeFecha, textoDeTerritorio, textoDeVigencia } from '../textos'

interface Props {
  ficha: Ficha
  /** Solo contactos, horarios y direcciones: lo que hace falta para articular. */
  resumida?: boolean
  /** Si está, cada contacto vigente tiene un botón para avisar que no funciona. */
  alAvisar?: (campo: Campo, dato: Dato) => void
}

/** Todos los datos con su fuente, su fecha y su vigencia. Lo que falta se dice, no se omite. */
export function DatosDeLaFicha({ ficha, resumida = false, alAvisar }: Props) {
  const { datos, coberturas, fuentes, revisada, institucion } = ficha
  const funciones = resumida ? coberturas.filter((c) => c.vigencia.estado !== 'DESCARTADO') : coberturas
  const contactos = datos.filter(esDeContacto)
  const otros = datos.filter((g) => !esDeContacto(g) && (!resumida || g.campo === 'HORARIO' || g.campo === 'DIRECCION'))

  return (
    <div className="datos">
      {funciones.length > 0 ? (
        <Funciones coberturas={funciones} />
      ) : (
        !resumida && <Faltante titulo="Funciones en la red" texto="Sin funciones informadas" />
      )}
      {contactos.map((g) => (
        <Grupo key={g.campo} grupo={g} {...(alAvisar && { alAvisar })} />
      ))}
      {contactos.length === 0 && <Faltante titulo="Contactos" texto={SIN_CONTACTOS} />}
      {!otros.some((g) => g.campo === 'HORARIO') && <Faltante titulo="Horarios" texto="Horario sin informar" />}
      {otros.map((g) => (
        <Grupo key={g.campo} grupo={g} direccion={g.campo === 'DIRECCION' ? institucion.direccion : null} />
      ))}
      {!resumida && <FuentesDeLaFicha fuentes={fuentes} />}
      <p className="small">
        Revisión documental: {revisada ? textoDeFecha(revisada) : 'sin fecha'}.
        {!resumida && ' No confirma los datos: comprobalos con la institución antes de derivar.'}
      </p>
    </div>
  )
}

function FuentesDeLaFicha({ fuentes }: { fuentes: Fuente[] }) {
  return (
    <section>
      <h4>Fuentes de la ficha</h4>
      {fuentes.length > 0 ? (
        <ul>
          {fuentes.map((f, n) => (
            <li key={n}>
              <TextoDeFuente fuente={f} />
            </li>
          ))}
        </ul>
      ) : (
        <p>Sin fuentes informadas</p>
      )}
    </section>
  )
}

/** Qué función cumple y para qué localidades (RF-30). */
function Funciones({ coberturas }: { coberturas: Cobertura[] }) {
  return (
    <section>
      <h4>Funciones en la red</h4>
      <ul>
        {coberturas.map(({ funcion, localidades, vigencia, fuente }) => (
          <li key={funcion.codigo}>
            <span className="valor">{funcion.nombre}</span>{' '}
            <span className={`vigencia ${vigencia.estado.toLowerCase()}`}>{textoDeVigencia(vigencia)}</span>
            <span className="respaldo">
              {localidades.length > 0 && 'Para: '}
              {textoDeTerritorio(localidades)}
            </span>
            <TextoDeRespaldo fuente={fuente} />
          </li>
        ))}
      </ul>
    </section>
  )
}

/** De dónde sale un dato o una función. */
function TextoDeRespaldo({ fuente }: { fuente: Fuente | null }) {
  return (
    <span className="respaldo">
      {fuente ? (
        <>
          {/* Varias ya se llaman «Fuente…». */}
          {!fuente.nombre.startsWith('Fuente') && 'Fuente: '}
          <TextoDeFuente fuente={fuente} />
        </>
      ) : (
        'Fuente sin informar'
      )}
    </span>
  )
}

interface GrupoProps {
  grupo: GrupoDeDatos
  direccion?: string | null
  alAvisar?: (campo: Campo, dato: Dato) => void
}

/** `direccion` es la principal de la ficha: también se muestra si no coincide con la de las fuentes. */
function Grupo({ grupo, direccion = null, alAvisar }: GrupoProps) {
  const descartado = (d: Dato) => d.vigencia.estado === 'DESCARTADO'
  const valores = [...grupo.valores.filter((d) => !descartado(d)), ...grupo.valores.filter(descartado)]
  return (
    <section>
      <h4>{NOMBRE_DE_CAMPO[grupo.campo]}</h4>
      {grupo.fuentesDifieren && (
        <p className="difieren">
          <strong>Las fuentes informan distinto.</strong>
          {direccion && ` La dirección principal de la ficha es ${direccion}.`}
        </p>
      )}
      <ul>
        {valores.map((d) => (
          <li key={d.id}>
            <span className="valor">{d.valor}</span>{' '}
            <span className={`vigencia ${d.vigencia.estado.toLowerCase()}`}>{textoDeVigencia(d.vigencia)}</span>
            <TextoDeRespaldo fuente={d.fuente} />
            {d.aclaracion && <span className="respaldo">{d.aclaracion}</span>}
            {alAvisar && !descartado(d) && (
              <button
                type="button"
                className="no-funciona"
                aria-label={`No funciona: ${d.valor}`}
                onClick={() => {
                  alAvisar(grupo.campo, d)
                }}
              >
                No funciona
              </button>
            )}
          </li>
        ))}
      </ul>
    </section>
  )
}

export function TextoDeFuente({ fuente }: { fuente: Fuente }) {
  return (
    <>
      {fuente.enlace ? (
        <a target="_blank" rel="noopener" href={fuente.enlace}>
          {fuente.nombre} ↗
        </a>
      ) : (
        fuente.nombre
      )}
      {' · '}
      {fuente.fecha ? textoDeFecha(fuente.fecha) : 'sin fecha'}
    </>
  )
}

function Faltante({ titulo, texto }: { titulo: string; texto: string }) {
  return (
    <section>
      <h4>{titulo}</h4>
      <p>{texto}</p>
    </section>
  )
}
