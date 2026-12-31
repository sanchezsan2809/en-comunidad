import { useCallback, useEffect, useRef, useState } from 'react'
import { type Catalogos, pedir, type Propuesta } from '../api/cliente'
import { mensajeDe, useSesion } from '../sesion'
import {
  NOMBRE_DE_CAMPO,
  NOMBRE_DE_ESTADO_DE_PROPUESTA,
  NOMBRE_DE_MOTIVO,
  nombreDeFuncion,
  plural,
  textoDeCobertura,
  textoDeDia,
  textoDeValor,
  tituloDePropuesta,
} from '../textos'
import { TextoDeFuente } from './DatosDeLaFicha'
import { FormularioDeRespuesta } from './FormularioDePropuesta'
import { Renglon } from './Renglon'

interface Props {
  catalogos: Catalogos | null
  /** Cambia al enviar una propuesta desde esta pantalla: hay que volver a pedir la lista. */
  envios: number
  alProponer: () => void
  alVolver: () => void
}

/** Lo que envió la propia cuenta y en qué quedó. */
export function PantallaDePropuestas({ catalogos, envios, alProponer, alVolver }: Props) {
  const { usuario, conCuenta, pedirIngreso } = useSesion()
  const [propuestas, setPropuestas] = useState<{ de: string; lista: Propuesta[] } | null>(null)
  const [error, setError] = useState('')
  const [aviso, setAviso] = useState('')
  const titulo = useRef<HTMLHeadingElement>(null)
  const id = usuario && !usuario.debeCambiarClave ? usuario.id : null
  // Si se ingresa con otra cuenta, las de la anterior no se muestran.
  const lista = id && propuestas?.de === id ? propuestas.lista : null

  useEffect(() => {
    titulo.current?.focus()
  }, [])

  const cargar = useCallback(async () => {
    if (!id) {
      return
    }
    try {
      const respuesta = await conCuenta(() => pedir('/api/v1/propuestas/mias'))
      setPropuestas({ de: id, lista: respuesta.propuestas })
      setError('')
    } catch (e) {
      setError(mensajeDe(e))
    }
  }, [conCuenta, id])

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect -- El estado cambia al llegar la respuesta.
    void cargar()
  }, [usuario, envios, cargar])

  const alResponder = () => {
    setAviso('Recibimos tu respuesta. La propuesta vuelve a estar pendiente de revisión.')
    titulo.current?.focus()
    void cargar()
  }

  return (
    <main className="cuentas">
      <button type="button" className="light-button" onClick={alVolver}>
        Volver al directorio
      </button>
      <h1 ref={titulo} tabIndex={-1}>
        Mis propuestas
      </h1>
      <p role="status">{aviso}</p>
      {usuario === null && (
        <>
          <p>Para ver tus propuestas hay que ingresar.</p>
          <button type="button" className="save-effector" onClick={pedirIngreso}>
            Ingresar con una cuenta
          </button>
        </>
      )}
      {usuario?.debeCambiarClave && <p>Antes, cambiá tu clave temporal.</p>}
      {id && error && (
        <div className="aviso" role="alert">
          <p>{error}</p>
          <button type="button" className="save-effector" onClick={() => void cargar()}>
            Volver a intentar
          </button>
        </div>
      )}
      {id && (
        <>
          <p>Lo que enviás no cambia el directorio hasta que otra persona lo revisa.</p>
          <button type="button" className="save-effector" onClick={alProponer}>
            Proponer una institución
          </button>
          <section aria-labelledby="titulo-de-propuestas">
            <h2 id="titulo-de-propuestas">
              {lista ? plural(lista.length, 'propuesta', 'propuestas') : error ? 'Tus propuestas' : 'Cargando propuestas…'}
            </h2>
            {lista?.length === 0 && (
              <p>Todavía no enviaste ninguna. Para corregir un dato, abrí la ficha de la institución.</p>
            )}
            <ul className="lista-de-cuentas">
              {lista?.map((p) => (
                <Enviada key={p.id} propuesta={p} catalogos={catalogos} alResponder={alResponder} />
              ))}
            </ul>
          </section>
        </>
      )}
    </main>
  )
}

function Enviada(props: { propuesta: Propuesta; catalogos: Catalogos | null; alResponder: () => void }) {
  const { propuesta: p, catalogos, alResponder } = props
  const [respondiendo, setRespondiendo] = useState(false)
  const titulo = tituloDePropuesta(p)

  return (
    <li>
      <h3>{titulo}</h3>
      <span className="result-meta">
        {[p.institucion?.nombre ?? p.alta?.nombre, 'Enviada'].filter(Boolean).join(' · ')} el {textoDeDia(p.creada)}
      </span>
      <span className={`pending-badge propuesta-${p.estado.toLowerCase()}`}>{NOMBRE_DE_ESTADO_DE_PROPUESTA[p.estado]}</span>
      <dl className="facts">
        {p.anterior && <Renglon nombre={p.clase === 'AVISO' ? 'No funciona' : 'Decía'} valor={textoDeValor(p, p.anterior)} />}
        {p.valor && <Renglon nombre="Propusiste" valor={textoDeValor(p, p.valor)} />}
        {p.cobertura && (
          <>
            <Renglon nombre="Función" valor={nombreDeFuncion(p.cobertura.funcion, catalogos)} />
            <Renglon nombre="Propusiste" valor={textoDeCobertura(p.cobertura)} />
          </>
        )}
        {p.alta && (
          <>
            <Renglon nombre="Localidad" valor={p.alta.localidad} />
            <Renglon nombre="Tipo" valor={p.alta.tipo} />
            {p.alta.direccion && <Renglon nombre="Dirección" valor={p.alta.direccion} />}
            {p.alta.cobertura && (
              <>
                <Renglon nombre="Función" valor={nombreDeFuncion(p.alta.cobertura.funcion, catalogos)} />
                <Renglon nombre="Para" valor={textoDeCobertura(p.alta.cobertura)} />
              </>
            )}
            {p.alta.datos.map((d) => (
              <Renglon key={d.campo} nombre={NOMBRE_DE_CAMPO[d.campo]} valor={d.valor} />
            ))}
          </>
        )}
        {p.fuente && (
          <div>
            <dt>Fuente:</dt>{' '}
            <dd>
              <TextoDeFuente fuente={p.fuente} />
            </dd>
          </div>
        )}
        {p.pedido && <Renglon nombre="Te pidieron" valor={p.pedido} />}
        {p.respuesta && <Renglon nombre="Respondiste" valor={p.respuesta} />}
        {p.motivo && <Renglon nombre="Motivo del rechazo" valor={NOMBRE_DE_MOTIVO[p.motivo]} />}
        {p.clase === 'BORRADA' && <Renglon nombre="Lo que decía" valor="se borró" />}
      </dl>
      {p.estado === 'CON_DATOS_PEDIDOS' && (
        <>
          <div className="popup-actions">
            <button
              type="button"
              className="save-effector"
              aria-expanded={respondiendo}
              aria-label={`Completar los datos de: ${titulo}`}
              onClick={() => {
                setRespondiendo(!respondiendo)
              }}
            >
              Completar los datos
            </button>
          </div>
          {respondiendo && <FormularioDeRespuesta propuesta={p} catalogos={catalogos} alEnviar={alResponder} />}
        </>
      )}
    </li>
  )
}
