import { useEffect, useId, useRef, useState } from 'react'
import type { ConsultaDeRecorrido, Institucion } from '../api/cliente'
import { useSesion } from '../sesion'
import { NOMBRE_DE_GESTION, plural } from '../textos'
import { useAcuerdos } from '../useAcuerdos'
import { useRecorrido } from '../useRecorrido'
import type { useSituaciones } from '../useSituaciones'
import { Buscador } from './Buscador'
import { Emergencias } from './Emergencias'
import { Opciones } from './Formulario'
import type { Tema } from './FormularioDePropuesta'
import { PasosDelRecorrido } from './PasosDelRecorrido'

type Contexto = NonNullable<ConsultaDeRecorrido['contexto']>

interface Props {
  disponibles: ReturnType<typeof useSituaciones>
  /** El punto de partida, si había uno. */
  inicial: Institucion | null
  alProponer: (tema: Tema) => void
  alVolver: () => void
}

/**
 * Qué hacer ante una situación (RF-31 a RF-34). Lo elegido vive solo en este componente: no va en la dirección, en el
 * historial ni en el almacenamiento del navegador (ADR 12). Al salir se pierde, a propósito.
 */
export function PantallaDeRecorrido({ disponibles, inicial, alProponer, alVolver }: Props) {
  const { usuario } = useSesion()
  const [escuela, setEscuela] = useState(inicial)
  const [elegida, setElegida] = useState('')
  const [contexto, setContexto] = useState<Contexto>(() => segunLaFicha(inicial))
  const [quien, setQuien] = useState(usuario?.id)
  const titulo = useRef<HTMLHeadingElement>(null)

  // Al cerrar la sesión la pantalla queda para otra persona.
  if (usuario?.id !== quien) {
    setQuien(usuario?.id)
    if (quien !== undefined) {
      setEscuela(null)
      setElegida('')
      setContexto({})
    }
  }

  useEffect(() => {
    titulo.current?.focus()
  }, [])

  // El pedido dice solo la escuela: no por qué se consulta (ADR 12).
  const { acuerdos, error: sinAcuerdos, recargar } = useAcuerdos(escuela?.id ?? null)
  const { situaciones, error: sinSituaciones, cargando: buscandoSituaciones, reintentar } = disponibles
  const situacion = situaciones.find((s) => clave(s) === elegida)
  const { recorrido, error, cargando, reintentar: reconsultar } = useRecorrido(
    escuela && situacion
      ? { situacion: situacion.codigo, version: situacion.version, escuela: escuela.id, contexto }
      : null,
  )

  return (
    <main className="cuentas recorrido">
      <button type="button" className="light-button" onClick={alVolver}>
        Volver al directorio
      </button>
      <Emergencias primero />
      <h1 ref={titulo} tabIndex={-1}>
        Qué hacer ante una situación
      </h1>
      <p>
        Los pasos que indica la guía provincial y a quién recurrir desde tu escuela. No evalúa la gravedad ni reemplaza el
        criterio del equipo.
      </p>
      <p className="advertencia">
        <strong>La aplicación no guarda esta consulta:</strong> ni la escuela, ni la situación, ni tus respuestas. Si
        recargás o salís de esta pantalla, se empieza de nuevo.
      </p>
      {sinSituaciones && (
        <div className="aviso" role="alert">
          <p>{sinSituaciones}</p>
          <button type="button" className="save-effector" onClick={reintentar}>
            Volver a intentar
          </button>
        </div>
      )}
      {buscandoSituaciones && <p role="status">Buscando los recorridos…</p>}
      {!sinSituaciones && !buscandoSituaciones && situaciones.length === 0 && (
        <p className="empty">Todavía no hay recorridos publicados.</p>
      )}
      {situaciones.length > 0 && (
        // Sin autocompletar: algunos navegadores guardan lo elegido y lo reponen al recargar.
        <form
          className="formulario"
          autoComplete="off"
          onSubmit={(e) => {
            e.preventDefault()
          }}
        >
          <div className="con-sugerencias">
            <Buscador
              key={usuario?.id}
              etiqueta="Escuela"
              inicial={escuela?.nombre ?? ''}
              alElegir={(nueva) => {
                setEscuela(nueva)
                // La gestión y el EOE son de la escuela anterior. La edad, no.
                setContexto(({ edad }) => ({ ...(edad && { edad }), ...segunLaFicha(nueva) }))
              }}
            />
            {escuela && (
              <p className="small">
                Se consulta para {escuela.nombre}, en {escuela.localidad}.
              </p>
            )}
          </div>
          <Opciones
            etiqueta="Situación"
            valor={situacion ? elegida : ''}
            alElegir={setElegida}
            opciones={situaciones.map((s) => [
              clave(s),
              s.estado === 'PUBLICADO' ? s.nombre : `${s.nombre} (borrador, versión ${String(s.version)})`,
            ])}
          />
          {situacion?.aclaracion && <p className="small">{situacion.aclaracion}</p>}
          <Preguntas escuela={escuela} contexto={contexto} alContestar={setContexto} />
        </form>
      )}
      {situaciones.length > 0 && !(escuela && situacion) && (
        <p className="empty">Elegí la escuela y la situación para ver los pasos.</p>
      )}
      <p className="solo-lectores" role="status">
        {recorrido && !cargando && plural(recorrido.pasos.length, 'paso', 'pasos')}
      </p>
      {cargando && !recorrido && <p>Buscando los pasos…</p>}
      {error && (
        <div className="aviso" role="alert">
          <p>
            <strong>{error}</strong>
          </p>
          <button type="button" className="save-effector" onClick={reconsultar}>
            Volver a intentar
          </button>
        </div>
      )}
      {recorrido && sinAcuerdos && (
        <div className="aviso" role="alert">
          <p>No pudimos buscar los acuerdos de tu escuela. Los pasos están completos.</p>
          <button type="button" className="save-effector" onClick={recargar}>
            Volver a buscar los acuerdos
          </button>
        </div>
      )}
      {recorrido && escuela && (
        <PasosDelRecorrido
          key={`${escuela.id} ${elegida}`}
          recorrido={recorrido}
          localidad={escuela.localidad}
          escuela={escuela.id}
          acuerdos={acuerdos?.acuerdos ?? []}
          cargando={cargando}
          alProponer={alProponer}
          alReconsultar={reconsultar}
        />
      )}
    </main>
  )
}

/** Un borrador y uno publicado de la misma situación son dos opciones. */
const clave = (s: { codigo: string; version: number }) => `${s.codigo} ${String(s.version)}`

const segunLaFicha = (escuela: Institucion | null): Contexto => (escuela?.gestion ? { gestion: escuela.gestion } : {})

interface PreguntasProps {
  escuela: Institucion | null
  contexto: Contexto
  alContestar: (contexto: Contexto) => void
}

/** Son opcionales y no hay otras. Lo que no se contesta no se manda. */
function Preguntas({ escuela, contexto, alContestar }: PreguntasProps) {
  const { edad, gestion, conEquipoDeOrientacion: equipo } = contexto
  return (
    <>
      <Pregunta<NonNullable<Contexto['edad']>>
        texto="¿Qué edad tiene?"
        valor={edad}
        opciones={[
          ['Menor de 18', 'MENOR_DE_18'],
          ['18 o más', 'ADULTA'],
        ]}
        alElegir={(nueva) => {
          alContestar(conRespuesta(contexto, 'edad', nueva))
        }}
      />
      <Pregunta<NonNullable<Contexto['gestion']>>
        texto="¿Qué gestión tiene la escuela?"
        ayuda={gestion && gestion === escuela?.gestion ? 'Es la que dice su ficha. Podés cambiarla.' : undefined}
        valor={gestion}
        opciones={[
          [NOMBRE_DE_GESTION.ESTATAL, 'ESTATAL'],
          [NOMBRE_DE_GESTION.PRIVADA, 'PRIVADA'],
          [NOMBRE_DE_GESTION.COMUNITARIA, 'COMUNITARIA'],
        ]}
        alElegir={(nueva) => {
          alContestar(conRespuesta(contexto, 'gestion', nueva))
        }}
      />
      <Pregunta
        texto="¿Tiene Equipo de Orientación Escolar (EOE)?"
        valor={equipo}
        opciones={[
          ['Sí', true],
          ['No', false],
        ]}
        alElegir={(nueva) => {
          alContestar(conRespuesta(contexto, 'conEquipoDeOrientacion', nueva))
        }}
      />
    </>
  )
}

function conRespuesta<C extends keyof Contexto>(contexto: Contexto, campo: C, valor: Contexto[C] | undefined): Contexto {
  const nuevo = { ...contexto }
  if (valor === undefined) {
    // eslint-disable-next-line @typescript-eslint/no-dynamic-delete -- Es una de las tres preguntas.
    delete nuevo[campo]
  } else {
    nuevo[campo] = valor
  }
  return nuevo
}

interface PreguntaProps<T> {
  texto: string
  ayuda?: string | undefined
  valor: T | undefined
  opciones: [nombre: string, valor: T][]
  alElegir: (valor: T | undefined) => void
}

function Pregunta<T>({ texto, ayuda, valor, opciones, alElegir }: PreguntaProps<T>) {
  const id = useId()
  const todas: [string, T | undefined][] = [...opciones, ['No lo sé', undefined]]
  return (
    <fieldset aria-describedby={ayuda && `${id}-ayuda`}>
      <legend>{texto}</legend>
      <div className="scope">
        {todas.map(([nombre, opcion]) => (
          <label key={nombre}>
            <input
              type="radio"
              name={id}
              checked={valor === opcion}
              onChange={() => {
                alElegir(opcion)
              }}
            />
            <span>{nombre}</span>
          </label>
        ))}
      </div>
      {ayuda && (
        <p className="small" id={`${id}-ayuda`}>
          {ayuda}
        </p>
      )}
    </fieldset>
  )
}
