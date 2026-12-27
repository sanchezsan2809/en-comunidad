import type { Dato, Ficha, Fuente, GrupoDeDatos } from '../api/cliente'
import { NOMBRE_DE_CAMPO, textoDeFecha, textoDeVigencia } from '../textos'

const DE_CONTACTO: GrupoDeDatos['campo'][] = ['TELEFONO', 'CORREO', 'INSTAGRAM', 'CONTACTO']

/** Todos los datos con su fuente, su fecha y su vigencia. Lo que falta se dice, no se omite. */
export function DatosDeLaFicha({ ficha }: { ficha: Ficha }) {
  const { datos, fuentes, revisada, institucion } = ficha
  const contactos = datos.filter((g) => DE_CONTACTO.includes(g.campo))
  const otros = datos.filter((g) => !DE_CONTACTO.includes(g.campo))

  return (
    <div className="datos">
      {contactos.map((g) => (
        <Grupo key={g.campo} grupo={g} />
      ))}
      {contactos.length === 0 && <Faltante titulo="Contactos" texto="Sin contactos publicados" />}
      {!otros.some((g) => g.campo === 'HORARIO') && <Faltante titulo="Horarios" texto="Horario sin informar" />}
      {otros.map((g) => (
        <Grupo key={g.campo} grupo={g} direccion={g.campo === 'DIRECCION' ? institucion.direccion : null} />
      ))}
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
        <p className="small">
          Revisión documental: {revisada ? textoDeFecha(revisada) : 'sin fecha'}. No confirma los datos: comprobalos con
          la institución antes de derivar.
        </p>
      </section>
    </div>
  )
}

/** `direccion` es la principal de la ficha: también se muestra si no coincide con la de las fuentes. */
function Grupo({ grupo, direccion = null }: { grupo: GrupoDeDatos; direccion?: string | null }) {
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
        {valores.map((d, n) => (
          <li key={n}>
            <span className="valor">{d.valor}</span>{' '}
            <span className={`vigencia ${d.vigencia.estado.toLowerCase()}`}>{textoDeVigencia(d.vigencia)}</span>
            <span className="respaldo">
              {d.fuente ? (
                <>
                  {/* Varias ya se llaman «Fuente…». */}
                  {!d.fuente.nombre.startsWith('Fuente') && 'Fuente: '}
                  <TextoDeFuente fuente={d.fuente} />
                </>
              ) : (
                'Fuente sin informar'
              )}
            </span>
            {d.aclaracion && <span className="respaldo">{d.aclaracion}</span>}
          </li>
        ))}
      </ul>
    </section>
  )
}

function TextoDeFuente({ fuente }: { fuente: Fuente }) {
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
