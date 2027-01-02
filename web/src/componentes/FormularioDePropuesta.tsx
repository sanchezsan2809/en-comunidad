import { useEffect, useRef, useState } from 'react'
import { type Catalogos, enviar, type Ficha, type Propuesta, type PropuestaNueva } from '../api/cliente'
import {
  aIso,
  type Atributo,
  type Campo as CampoDeFicha,
  CAMPOS_PROPONIBLES,
  CONFIRMACION,
  hoy,
  NOMBRE_DE_ATRIBUTO,
  NOMBRE_DE_CAMPO,
  NOMBRE_DE_GESTION,
  nombreDeFuncion,
  textoDeFecha,
  textoDeTerritorio,
} from '../textos'
import { useSesion } from '../sesion'
import { Localidades } from './CamposDeCobertura'
import { AreaDeTexto, Campo, Formulario, Opciones } from './Formulario'

/** Sobre qué es la propuesta. Al responder sale de la que ya se envió, y no se puede cambiar. */
export type Tema =
  | { clase: 'ALTA'; funcion?: string; localidad?: string }
  | { clase: 'CORRECCION'; ficha: Ficha }
  | { clase: 'COBERTURA'; ficha: Ficha; funcion?: string }
  | { clase: 'AVISO'; ficha: Ficha; campo: CampoDeFicha; dato: string; valor: string }

interface Props {
  tema: Tema
  catalogos: Catalogos | null
  alEnviar: () => void
}

export function FormularioDePropuesta({ tema, catalogos, alEnviar }: Props) {
  const { conCuenta } = useSesion()
  const cuerpo = useRef<HTMLDivElement>(null)

  useEffect(() => {
    // También si aparece después de ingresar: el botón que tenía el foco ya no está.
    cuerpo.current?.querySelector<HTMLElement>('input, select, textarea, button')?.focus()
  }, [])

  const mandar = async (propuesta: PropuestaNueva) => {
    await conCuenta(() => enviar('post', '/api/v1/propuestas', propuesta))
    alEnviar()
  }

  return (
    <div ref={cuerpo}>
      {tema.clase === 'ALTA' && <FormularioDeAlta funcion={tema.funcion} enLocalidad={tema.localidad} catalogos={catalogos} alMandar={mandar} />}
      {tema.clase === 'CORRECCION' && <FormularioDeCorreccion ficha={tema.ficha} catalogos={catalogos} alMandar={mandar} />}
      {tema.clase === 'COBERTURA' && (
        <FormularioDeCobertura ficha={tema.ficha} funcion={tema.funcion} catalogos={catalogos} alMandar={mandar} />
      )}
      {tema.clase === 'AVISO' && (
        <Formulario
          boton="Avisar que no funciona"
          alEnviar={() => mandar({ clase: 'AVISO', institucion: tema.ficha.institucion.id, dato: tema.dato })}
        >
          <p>
            {NOMBRE_DE_CAMPO[tema.campo]} de {tema.ficha.institucion.nombre}: <strong className="valor">{tema.valor}</strong>
          </p>
          <p className="small">
            Si sabés cuál es el correcto, cerrá este aviso y usá «Proponer una corrección»: así también queda el nuevo.
          </p>
        </Formulario>
      )}
    </div>
  )
}

/** Completa lo que pidió quien revisa. Vuelve a mandar la propuesta entera. */
export function FormularioDeRespuesta(props: { propuesta: Propuesta; catalogos: Catalogos | null; alEnviar: () => void }) {
  const { propuesta, catalogos, alEnviar } = props
  const { conCuenta } = useSesion()

  const mandar = async (corregida: PropuestaNueva) => {
    await conCuenta(() => enviar('post', '/api/v1/propuestas/{id}/respuesta', corregida, { id: propuesta.id }))
    alEnviar()
  }

  if (propuesta.clase === 'ALTA') {
    return <FormularioDeAlta previa={propuesta} catalogos={catalogos} alMandar={mandar} />
  }
  if (propuesta.clase === 'COBERTURA') {
    return <FormularioDeCobertura previa={propuesta} catalogos={catalogos} alMandar={mandar} />
  }
  return propuesta.clase === 'AVISO' ? (
    <RespuestaAUnAviso alMandar={(respuesta) => mandar({ clase: 'AVISO', dato: propuesta.dato ?? '', respuesta })} />
  ) : (
    <FormularioDeCorreccion previa={propuesta} catalogos={catalogos} alMandar={mandar} />
  )
}

function RespuestaAUnAviso({ alMandar }: { alMandar: (respuesta: string) => Promise<void> }) {
  const [respuesta, setRespuesta] = useState('')
  return (
    <Formulario boton="Enviar la respuesta" alEnviar={() => alMandar(respuesta)}>
      <Advertencia />
      <Respuesta requerida valor={respuesta} alEscribir={setRespuesta} />
    </Formulario>
  )
}

interface CorreccionProps {
  ficha?: Ficha
  previa?: Propuesta
  catalogos: Catalogos | null
  alMandar: (propuesta: PropuestaNueva) => Promise<void>
}

const ATRIBUTOS = Object.keys(NOMBRE_DE_ATRIBUTO) as Atributo[]
const esAtributo = (que: string): que is Atributo => (ATRIBUTOS as string[]).includes(que)
const esCampo = (que: string): que is CampoDeFicha => (CAMPOS_PROPONIBLES as string[]).includes(que)

/** Valor de «Reemplaza a» para sumar un dato sin tocar los que hay. */
const NINGUNO = 'ninguno'

function FormularioDeCorreccion({ ficha, previa, catalogos, alMandar }: CorreccionProps) {
  const [que, setQue] = useState<string>(previa?.atributo ?? previa?.campo ?? '')
  const [reemplaza, setReemplaza] = useState(previa?.dato ?? '')
  const [valor, setValor] = useState(previa?.valor ?? '')
  const [fuente, setFuente] = useState(() => fuenteInicial(previa))
  const [respuesta, setRespuesta] = useState('')
  const vigentes =
    ficha?.datos.find((g) => g.campo === que)?.valores.filter((d) => d.vigencia.estado !== 'DESCARTADO') ?? []

  const mandar = () => {
    const comun = { valor, fuente: aFuente(fuente), ...(ficha && { institucion: ficha.institucion.id }), ...(previa && { respuesta }) }
    if (esAtributo(que)) {
      return alMandar({ ...comun, clase: 'ATRIBUTO', atributo: que })
    }
    return alMandar({
      ...comun,
      clase: 'DATO',
      ...(esCampo(que) && { campo: que }),
      ...(reemplaza && reemplaza !== NINGUNO && { dato: reemplaza }),
    })
  }

  return (
    <Formulario boton={previa ? 'Enviar la respuesta' : 'Enviar la propuesta'} alEnviar={mandar}>
      <Advertencia />
      {previa ? (
        <Respuesta valor={respuesta} alEscribir={setRespuesta} />
      ) : (
        <Opciones
          etiqueta="Qué querés corregir o agregar"
          valor={que}
          alElegir={(nuevo) => {
            setQue(nuevo)
            setReemplaza('')
            setValor('')
          }}
          opciones={[...ATRIBUTOS.map((a) => [a, NOMBRE_DE_ATRIBUTO[a]]), ...CAMPOS_PROPONIBLES.map((c) => [c, NOMBRE_DE_CAMPO[c]])]}
        />
      )}
      {ficha && esAtributo(que) && <p className="small">Ahora dice: {valorActual(ficha, que)}</p>}
      {vigentes.length > 0 && (
        <Opciones
          etiqueta="Reemplaza a"
          valor={reemplaza}
          alElegir={setReemplaza}
          opciones={[...vigentes.map((d) => [d.id, d.valor]), [NINGUNO, 'Ninguno: es un dato más']]}
        />
      )}
      {que && <Valor que={que} valor={valor} catalogos={catalogos} alEscribir={setValor} />}
      <DatosDeLaFuente fuente={fuente} alCambiar={setFuente} />
    </Formulario>
  )
}

/** La función ya elegida, si se llega buscando quién la cumple. */
interface ConFuncion {
  funcion?: string | undefined
}

/** Sobre una función que ya cumple hay que decir qué pasó. Una nueva solo se puede sumar. */
function FormularioDeCobertura({ ficha, funcion: inicial = '', previa, catalogos, alMandar }: CorreccionProps & ConFuncion) {
  const [funcion, setFuncion] = useState(previa?.cobertura?.funcion ?? inicial)
  const [retira, setRetira] = useState(previa?.cobertura?.retira ? 'si' : '')
  const [fuente, setFuente] = useState(() => fuenteInicial(previa))
  const [respuesta, setRespuesta] = useState('')
  const cumplidas = ficha?.coberturas.filter((c) => c.vigencia.estado !== 'DESCARTADO') ?? []
  const actual = cumplidas.find((c) => c.funcion.codigo === funcion)
  const [localidades, setLocalidades] = useState(previa?.cobertura?.localidades ?? actual?.localidades ?? [])

  return (
    <Formulario
      boton={previa ? 'Enviar la respuesta' : 'Enviar la propuesta'}
      alEnviar={() =>
        alMandar({
          clase: 'COBERTURA',
          ...(ficha && { institucion: ficha.institucion.id }),
          cobertura: { funcion, localidades: retira === 'si' ? [] : localidades, retira: retira === 'si' },
          fuente: aFuente(fuente),
          ...(previa && { respuesta }),
        })
      }
    >
      <Advertencia />
      {previa ? (
        <>
          <p>
            Función: <strong>{nombreDeFuncion(funcion, catalogos)}</strong>
          </p>
          <Respuesta valor={respuesta} alEscribir={setRespuesta} />
        </>
      ) : (
        <Opciones
          etiqueta="Función"
          valor={funcion}
          alElegir={(nueva) => {
            setFuncion(nueva)
            setRetira('')
            setLocalidades(cumplidas.find((c) => c.funcion.codigo === nueva)?.localidades ?? [])
          }}
          opciones={(catalogos?.funcionesAsignables ?? []).map((f) => [f.codigo, f.nombre])}
        />
      )}
      {!previa && funcion && (
        <p className="small">
          {actual ? `Ahora dice: ${textoDeTerritorio(actual.localidades)}` : 'La ficha no dice que cumpla esta función.'}
        </p>
      )}
      {actual && (
        <Opciones
          etiqueta="Qué cambió"
          valor={retira}
          alElegir={setRetira}
          opciones={[
            ['no', 'Las localidades que atiende'],
            ['si', 'Dejó de cumplir esta función'],
          ]}
        />
      )}
      {funcion && retira !== 'si' && (
        <Localidades todas={catalogos?.localidades ?? []} marcadas={localidades} alMarcar={setLocalidades} />
      )}
      <DatosDeLaFuente fuente={fuente} alCambiar={setFuente} />
    </Formulario>
  )
}

function valorActual({ institucion }: Ficha, atributo: Atributo): string {
  switch (atributo) {
    case 'NOMBRE':
      return institucion.nombre
    case 'TIPO':
      return institucion.tipo
    case 'LOCALIDAD':
      return institucion.localidad
    case 'GESTION':
      return institucion.gestion ? NOMBRE_DE_GESTION[institucion.gestion] : 'sin informar'
  }
}

interface ValorProps {
  que: string
  valor: string
  catalogos: Catalogos | null
  alEscribir: (valor: string) => void
}

function Valor({ que, valor, catalogos, alEscribir }: ValorProps) {
  if (que === 'TIPO' || que === 'LOCALIDAD') {
    const nombres = (que === 'TIPO' ? catalogos?.tipos : catalogos?.localidades) ?? []
    return <Opciones etiqueta="Debería decir" valor={valor} alElegir={alEscribir} opciones={nombres.map((n) => [n, n])} />
  }
  if (que === 'GESTION') {
    return <Opciones etiqueta="Debería decir" valor={valor} alElegir={alEscribir} opciones={Object.entries(NOMBRE_DE_GESTION)} />
  }
  return que === 'NOMBRE' ? (
    <Campo etiqueta="Debería decir" required maxLength={200} value={valor} alEscribir={alEscribir} />
  ) : (
    esCampo(que) && <ValorDeCampo campo={que} etiqueta="Debería decir" requerido valor={valor} alEscribir={alEscribir} />
  )
}

const AYUDA: Partial<Record<CampoDeFicha, string>> = {
  TELEFONO: 'El de la institución. Con interno: 0230-400-0000 int. 12',
  CORREO: 'El de la institución o un área.',
  INSTAGRAM: 'Con @ o la dirección completa.',
  CONTACTO: 'Un área y su contacto, sin nombres de personas.',
  DIRECCION: 'Se muestra junto a la dirección actual. El punto del mapa no se mueve.',
}

interface ValorDeCampoProps {
  campo: CampoDeFicha
  etiqueta: string
  requerido?: boolean
  valor: string
  alEscribir: (valor: string) => void
}

function ValorDeCampo({ campo, etiqueta, requerido = false, valor, alEscribir }: ValorDeCampoProps) {
  const ayuda = AYUDA[campo]
  const comun = { etiqueta, required: requerido, value: valor, alEscribir, ...(ayuda && { ayuda }) }
  switch (campo) {
    case 'TELEFONO':
      return <Campo {...comun} type="tel" maxLength={200} />
    case 'CORREO':
      return <Campo {...comun} type="email" maxLength={200} />
    case 'INSTAGRAM':
      return <Campo {...comun} maxLength={200} />
    default:
      return <AreaDeTexto {...comun} maxLength={600} />
  }
}

type DatosDelAlta = Partial<Record<CampoDeFicha, string>>

function FormularioDeAlta(props: Omit<CorreccionProps, 'ficha'> & ConFuncion & { enLocalidad?: string | undefined }) {
  const { funcion: inicial = '', enLocalidad = '', previa, catalogos, alMandar } = props
  const alta = previa?.alta
  const [nombre, setNombre] = useState(alta?.nombre ?? '')
  const [localidad, setLocalidad] = useState(alta?.localidad ?? enLocalidad)
  const [tipo, setTipo] = useState(alta?.tipo ?? '')
  const [direccion, setDireccion] = useState(alta?.direccion ?? '')
  const [datos, setDatos] = useState<DatosDelAlta>(() =>
    Object.fromEntries(alta?.datos.map((d) => [d.campo, d.valor]) ?? []),
  )
  const [funcion, setFuncion] = useState(alta?.cobertura?.funcion ?? inicial)
  const [atiende, setAtiende] = useState(alta?.cobertura?.localidades ?? [])
  const [fuente, setFuente] = useState(() => fuenteInicial(previa))
  const [respuesta, setRespuesta] = useState('')

  const mandar = () =>
    alMandar({
      clase: 'ALTA',
      alta: {
        nombre,
        localidad,
        tipo,
        direccion: direccion.trim() || null,
        datos: CAMPOS_PROPONIBLES.flatMap((campo) => {
          const valor = datos[campo]?.trim()
          return valor ? [{ campo, valor }] : []
        }),
        cobertura: funcion ? { funcion, localidades: atiende, retira: false } : null,
      },
      fuente: aFuente(fuente),
      ...(previa && { respuesta }),
    })

  return (
    <Formulario boton={previa ? 'Enviar la respuesta' : 'Enviar la propuesta'} alEnviar={mandar}>
      <Advertencia />
      {previa && <Respuesta valor={respuesta} alEscribir={setRespuesta} />}
      <Campo etiqueta="Nombre de la institución" required maxLength={200} value={nombre} alEscribir={setNombre} />
      <Opciones
        etiqueta="Localidad"
        valor={localidad}
        alElegir={setLocalidad}
        opciones={(catalogos?.localidades ?? []).map((l) => [l, l])}
      />
      <Opciones etiqueta="Tipo" valor={tipo} alElegir={setTipo} opciones={(catalogos?.tipos ?? []).map((t) => [t, t])} />
      <Campo
        etiqueta="Dirección (opcional)"
        ayuda="La ubicación en el mapa queda pendiente hasta confirmarla."
        maxLength={200}
        value={direccion}
        alEscribir={setDireccion}
      />
      <fieldset>
        <legend>Otros datos (opcionales)</legend>
        {CAMPOS_PROPONIBLES.filter((campo) => campo !== 'DIRECCION').map((campo) => (
          <ValorDeCampo
            key={campo}
            campo={campo}
            etiqueta={NOMBRE_DE_CAMPO[campo]}
            valor={datos[campo] ?? ''}
            alEscribir={(valor) => {
              setDatos((antes) => ({ ...antes, [campo]: valor }))
            }}
          />
        ))}
      </fieldset>
      <Opciones
        etiqueta="Función en la red (opcional)"
        valor={funcion}
        ninguna="Ninguna o no lo sé"
        alElegir={(nueva) => {
          setFuncion(nueva)
          setAtiende([])
        }}
        opciones={(catalogos?.funcionesAsignables ?? []).map((f) => [f.codigo, f.nombre])}
      />
      {funcion && <Localidades todas={catalogos?.localidades ?? []} marcadas={atiende} alMarcar={setAtiende} />}
      <DatosDeLaFuente fuente={fuente} alCambiar={setFuente} />
    </Formulario>
  )
}

function Advertencia() {
  return (
    <p className="advertencia">
      No escribas datos de estudiantes ni de sus familias. Los contactos tienen que ser de la institución, no personales.
    </p>
  )
}

function Respuesta(props: { requerida?: boolean; valor: string; alEscribir: (valor: string) => void }) {
  const { requerida = false, valor, alEscribir } = props
  return (
    <AreaDeTexto
      etiqueta={requerida ? 'Tu respuesta' : 'Tu respuesta (opcional si corregís lo de abajo)'}
      required={requerida}
      maxLength={600}
      value={valor}
      alEscribir={alEscribir}
    />
  )
}

/** Lo que se escribió sobre la fuente. */
interface Fuente {
  clase: '' | 'DOCUMENTO' | 'CONFIRMACION'
  nombre: string
  enlace: string
  /** Como la escribe una persona. */
  fecha: string
  /** Como la entrega el selector de fechas. */
  dia: string
}

function fuenteInicial(previa: Propuesta | undefined): Fuente {
  const vacia = { nombre: '', enlace: '', fecha: '', dia: '' }
  if (!previa) {
    return { ...vacia, clase: '' }
  }
  const { nombre, enlace, fecha } = previa.fuente ?? { nombre: '', enlace: null, fecha: null }
  return nombre === CONFIRMACION
    ? { ...vacia, clase: 'CONFIRMACION', dia: fecha ?? '' }
    : { ...vacia, clase: 'DOCUMENTO', nombre, enlace: enlace ?? '', fecha: fecha ? textoDeFecha(fecha) : '' }
}

function aFuente({ clase, nombre, enlace, fecha, dia }: Fuente): NonNullable<PropuestaNueva['fuente']> {
  return clase === 'CONFIRMACION' ? { clase, fecha: dia } : { clase: 'DOCUMENTO', nombre, enlace, fecha: aIso(fecha) }
}

function DatosDeLaFuente({ fuente, alCambiar }: { fuente: Fuente; alCambiar: (fuente: Fuente) => void }) {
  const con = (campo: keyof Fuente) => (valor: string) => {
    alCambiar({ ...fuente, [campo]: valor })
  }
  return (
    <fieldset>
      <legend>Fuente</legend>
      <Opciones
        etiqueta="De dónde sale"
        valor={fuente.clase}
        alElegir={con('clase')}
        opciones={[
          ['DOCUMENTO', 'De un documento o un sitio'],
          ['CONFIRMACION', 'Lo confirmó la institución'],
        ]}
      />
      {fuente.clase === 'DOCUMENTO' && (
        <>
          <Campo
            etiqueta="Nombre del documento o sitio"
            required
            maxLength={200}
            value={fuente.nombre}
            alEscribir={con('nombre')}
          />
          <Campo
            etiqueta="Enlace (opcional)"
            type="url"
            placeholder="https://"
            maxLength={600}
            value={fuente.enlace}
            alEscribir={con('enlace')}
          />
          <Campo
            etiqueta="Fecha del documento (opcional)"
            ayuda="Un día, como 30/12/2026, o solo el año. Si no la dice, dejala vacía."
            value={fuente.fecha}
            alEscribir={con('fecha')}
          />
        </>
      )}
      {fuente.clase === 'CONFIRMACION' && (
        <Campo
          etiqueta="Qué día lo confirmó"
          ayuda="No hace falta decir con quién hablaste."
          type="date"
          required
          max={hoy()}
          value={fuente.dia}
          alEscribir={con('dia')}
        />
      )}
    </fieldset>
  )
}
