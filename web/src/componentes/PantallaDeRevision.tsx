import { type ReactNode, useCallback, useEffect, useRef, useState } from 'react'
import { type Catalogos, type Dato, enviar, pedir, type PorRevisar, type Propuesta } from '../api/cliente'
import { mensajeDe, useSesion } from '../sesion'
import {
  NOMBRE_DE_CAMPO,
  NOMBRE_DE_ESTADO_DE_PROPUESTA,
  NOMBRE_DE_MOTIVO,
  nombreDeFuncion,
  plural,
  textoDeCobertura,
  textoDeDia,
  textoDeTerritorio,
  textoDeValor,
  textoDeVigencia,
  tituloDePropuesta,
} from '../textos'
import { TextoDeFuente } from './DatosDeLaFicha'
import { AreaDeTexto, Casilla, Formulario, Opciones } from './Formulario'
import { Renglon } from './Renglon'

type Estado = Propuesta['estado']

interface Props {
  catalogos: Catalogos | null
  /** El directorio cambió: lo que se ve en las otras pantallas quedó viejo. */
  alPublicar: () => void
  alVolver: () => void
}

/** Bandeja de quienes revisan. Los permisos y los conflictos los decide la API en cada pedido. */
export function PantallaDeRevision({ catalogos, alPublicar, alVolver }: Props) {
  const { usuario, conCuenta, pedirIngreso } = useSesion()
  const [estado, setEstado] = useState<Estado>('PENDIENTE')
  const [bandeja, setBandeja] = useState<{ de: string; lista: PorRevisar[] } | null>(null)
  const [error, setError] = useState('')
  const [aviso, setAviso] = useState('')
  const titulo = useRef<HTMLHeadingElement>(null)
  const pedida = useRef('')
  const puede = usuario !== null && usuario !== undefined && usuario.rol !== 'CONSULTA' && !usuario.debeCambiarClave
  const clave = puede ? `${usuario.id}-${estado}` : ''
  const lista = bandeja?.de === clave ? bandeja.lista : null

  useEffect(() => {
    titulo.current?.focus()
  }, [])

  const cargar = useCallback(async () => {
    pedida.current = clave
    if (!clave) {
      return
    }
    try {
      const { propuestas } = await conCuenta(() => pedir('/api/v1/propuestas', { consulta: { estado } }))
      // Si mientras tanto se eligió otro estado, esta respuesta ya es vieja.
      if (pedida.current === clave) {
        setBandeja({ de: clave, lista: propuestas })
        setError('')
      }
    } catch (e) {
      setError(mensajeDe(e))
    }
  }, [conCuenta, clave, estado])

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect -- El estado cambia al llegar la respuesta.
    void cargar()
  }, [usuario, cargar])

  const alResolver = (mensaje: string, publicada: boolean) => {
    setAviso(mensaje)
    titulo.current?.focus()
    void cargar()
    if (publicada) {
      alPublicar()
    }
  }

  return (
    <main className="cuentas">
      <button type="button" className="light-button" onClick={alVolver}>
        Volver al directorio
      </button>
      <h1 ref={titulo} tabIndex={-1}>
        Revisar propuestas
      </h1>
      <p role="status">{aviso}</p>
      {usuario === null && (
        <>
          <p>Para revisar propuestas hay que ingresar.</p>
          <button type="button" className="save-effector" onClick={pedirIngreso}>
            Ingresar con una cuenta
          </button>
        </>
      )}
      {usuario && !puede && (
        <p>{usuario.debeCambiarClave ? 'Antes, cambiá tu clave temporal.' : 'Esta pantalla es solo para quienes revisan.'}</p>
      )}
      {puede && (
        <>
          <div className="filtro-de-estado">
            <label>
              Estado
              <select
                value={estado}
                onChange={(e) => {
                  setEstado(e.target.value as Estado)
                  setAviso('')
                }}
              >
                {Object.entries(NOMBRE_DE_ESTADO_DE_PROPUESTA).map(([codigo, nombre]) => (
                  <option key={codigo} value={codigo}>
                    {nombre}
                  </option>
                ))}
              </select>
            </label>
            <button type="button" className="save-effector" onClick={() => void cargar()}>
              Actualizar la lista
            </button>
          </div>
          {error && (
            <p className="aviso" role="alert">
              {error}
            </p>
          )}
          <section aria-labelledby="titulo-de-la-bandeja">
            <h2 id="titulo-de-la-bandeja">
              {lista ? plural(lista.length, 'propuesta', 'propuestas') : error ? 'Propuestas' : 'Cargando propuestas…'}
            </h2>
            {lista && lista.length > 1 && <p className="small">Las más antiguas van primero.</p>}
            {lista?.length === 0 && <p>No hay ninguna en este estado.</p>}
            <ul className="lista-de-cuentas">
              {lista?.map((p) => (
                // La versión en la clave: si cambió, los formularios abiertos ya no sirven.
                <Item key={`${p.propuesta.id}-${String(p.propuesta.version)}`} item={p} catalogos={catalogos} alResolver={alResolver} />
              ))}
            </ul>
          </section>
        </>
      )}
    </main>
  )
}

type Paso = 'aprobar' | 'pedir' | 'rechazar'

const PASOS: Record<Paso, string> = { aprobar: 'Aprobar', pedir: 'Pedir datos', rechazar: 'Rechazar' }

interface ItemProps {
  item: PorRevisar
  catalogos: Catalogos | null
  alResolver: (mensaje: string, publicada: boolean) => void
}

function Item({ item, catalogos, alResolver }: ItemProps) {
  const { propuesta: p, autor, propia } = item
  const [abierto, setAbierto] = useState<Paso | null>(null)
  const institucion = p.institucion?.nombre ?? p.alta?.nombre
  const titulo = `${tituloDePropuesta(p)}${institucion ? ` · ${institucion}` : ''}`
  const pasos: Paso[] =
    p.estado === 'PENDIENTE' ? ['aprobar', 'pedir', 'rechazar'] : p.estado === 'CON_DATOS_PEDIDOS' ? ['rechazar'] : []

  return (
    <li>
      <h3>{titulo}</h3>
      <span className="result-meta">
        Enviada el {textoDeDia(p.creada)} por <span className="correo">{propia ? 'vos' : autor}</span>
      </span>
      <Comparacion item={item} catalogos={catalogos} />
      {item.mismoNombre.length > 0 && (
        <p className="advertencia">
          Ya hay {plural(item.mismoNombre.length, 'institución', 'instituciones')} con ese nombre:{' '}
          {item.mismoNombre.map((i) => i.nombre).join(', ')}. Comprobá que no sea la misma.
        </p>
      )}
      {(p.pedido ?? p.motivo) && (
        <dl className="facts">
          {p.pedido && <Renglon nombre="Se pidió" valor={p.pedido} />}
          {p.respuesta && <Renglon nombre="Respondió" valor={p.respuesta} />}
          {p.motivo && <Renglon nombre="Motivo del rechazo" valor={NOMBRE_DE_MOTIVO[p.motivo]} />}
        </dl>
      )}
      {pasos.length > 0 && (
        <div className="popup-actions">
          {pasos.map((paso) => (
            <button
              key={paso}
              type="button"
              className="save-effector"
              aria-expanded={abierto === paso}
              aria-label={`${PASOS[paso]}: ${titulo}`}
              onClick={() => {
                setAbierto(abierto === paso ? null : paso)
              }}
            >
              {PASOS[paso]}
            </button>
          ))}
        </div>
      )}
      {abierto === 'aprobar' &&
        (item.puedeAprobar ? (
          <Aprobar item={item} catalogos={catalogos} alResolver={alResolver} />
        ) : (
          <p className="advertencia">
            {p.clase === 'ALTA'
              ? 'Es tu propuesta. Un alta la aprueba siempre otra persona, porque todavía no hay una institución que representar.'
              : 'Es tu propuesta. La tiene que aprobar otra persona, porque no representás a esta institución. Si la representás, pedile a administración que lo cargue en tu cuenta.'}
          </p>
        ))}
      {abierto === 'pedir' && <PedirDatos propuesta={p} alResolver={alResolver} />}
      {abierto === 'rechazar' && <Rechazar propuesta={p} alResolver={alResolver} />}
    </li>
  )
}

/** Lo que dice la ficha al lado de lo que se propone, cada uno con su fuente. */
function Comparacion({ item, catalogos }: Omit<ItemProps, 'alResolver'>) {
  const { propuesta: p, actuales, valorActual, coberturaActual } = item
  if (p.clase === 'BORRADA') {
    return <p>Se borró lo que decía.</p>
  }
  if (p.estado === 'APROBADA' || p.estado === 'RECHAZADA') {
    return (
      <div className="comparacion">
        {p.anterior && <Lado titulo="Decía">{<p className="valor">{textoDeValor(p, p.anterior)}</p>}</Lado>}
        <Propuesto propuesta={p} catalogos={catalogos} />
      </div>
    )
  }
  return (
    <div className="comparacion">
      {p.clase !== 'ALTA' && (
        <Lado titulo={p.clase === 'DATO' && !p.dato ? 'La ficha ya tiene' : 'La ficha dice'}>
          {p.clase === 'ATRIBUTO' ? (
            <p className="valor">{valorActual ? textoDeValor(p, valorActual) : 'Sin informar'}</p>
          ) : p.clase === 'COBERTURA' ? (
            coberturaActual ? (
              <>
                <p>{coberturaActual.funcion.nombre}</p>
                <p className="valor">{textoDeTerritorio(coberturaActual.localidades)}</p>
                <Respaldo dato={coberturaActual} />
              </>
            ) : (
              <p>No dice que cumpla esta función.</p>
            )
          ) : (
            actuales.map((d) => (
              <div key={d.id}>
                <p className="valor">{d.valor}</p>
                <Respaldo dato={d} />
              </div>
            ))
          )}
          {p.clase === 'DATO' && actuales.length === 0 && <p>Ningún dato de este campo.</p>}
        </Lado>
      )}
      <Propuesto propuesta={p} catalogos={catalogos} />
    </div>
  )
}

function Respaldo({ dato: { vigencia, fuente } }: { dato: Pick<Dato, 'vigencia' | 'fuente'> }) {
  return (
    <>
      <span className={`vigencia ${vigencia.estado.toLowerCase()}`}>{textoDeVigencia(vigencia)}</span>
      <span className="respaldo">{fuente ? <TextoDeFuente fuente={fuente} /> : 'Fuente sin informar'}</span>
    </>
  )
}

function Propuesto({ propuesta: p, catalogos }: { propuesta: Propuesta; catalogos: Catalogos | null }) {
  return (
    <Lado titulo={p.clase === 'AVISO' ? 'Aviso' : 'Se propone'}>
      {p.clase === 'AVISO' && <p className="valor">No funciona</p>}
      {p.valor && <p className="valor">{textoDeValor(p, p.valor)}</p>}
      {p.cobertura && (
        <>
          <p>{nombreDeFuncion(p.cobertura.funcion, catalogos)}</p>
          <p className="valor">{textoDeCobertura(p.cobertura)}</p>
        </>
      )}
      {p.alta && (
        <dl className="facts">
          <Renglon nombre="Nombre" valor={p.alta.nombre} />
          <Renglon nombre="Localidad" valor={p.alta.localidad} />
          <Renglon nombre="Tipo" valor={p.alta.tipo} />
          <Renglon nombre="Dirección" valor={p.alta.direccion ?? 'Sin informar'} />
          {p.alta.cobertura && (
            <>
              <Renglon nombre="Función" valor={nombreDeFuncion(p.alta.cobertura.funcion, catalogos)} />
              <Renglon nombre="Para" valor={textoDeCobertura(p.alta.cobertura)} />
            </>
          )}
          {p.alta.datos.map((d) => (
            <Renglon key={d.campo} nombre={NOMBRE_DE_CAMPO[d.campo]} valor={d.valor} />
          ))}
        </dl>
      )}
      {p.fuente && (
        <span className="respaldo">
          <TextoDeFuente fuente={p.fuente} />
        </span>
      )}
    </Lado>
  )
}

function Lado({ titulo, children }: { titulo: string; children: ReactNode }) {
  return (
    <div>
      <h4>{titulo}</h4>
      {children}
    </div>
  )
}

interface PasoProps {
  propuesta: Propuesta
  alResolver: (mensaje: string, publicada: boolean) => void
}

function Aprobar({ item: { propuesta: p, tieneContactos }, catalogos, alResolver }: ItemProps) {
  const { conCuenta } = useSesion()
  const [vigencia, setVigencia] = useState('')
  const [institucional, setInstitucional] = useState(false)
  const funcion = (p.cobertura ?? p.alta?.cobertura)?.funcion
  const siempreVisible = catalogos?.funcionesAsignables.some((f) => f.codigo === funcion && f.siempreVisible)

  const aprobar = async () => {
    await conCuenta(() =>
      enviar(
        'post',
        '/api/v1/propuestas/{id}/aprobacion',
        {
          version: p.version,
          ...(vigencia && { vigencia: vigencia as 'CONFIRMADO' | 'POR_CONFIRMAR' }),
          contactoInstitucional: institucional,
        },
        { id: p.id },
      ),
    )
    alResolver('Aprobaste la propuesta. El cambio ya está publicado.', true)
  }

  return (
    <Formulario boton="Aprobar y publicar" alEnviar={aprobar}>
      {p.atributo === 'LOCALIDAD' && (
        <p className="advertencia">Cambia solo la localidad: la dirección y el punto del mapa quedan como están. Comprobalos.</p>
      )}
      {siempreVisible && (
        <p className="advertencia">
          Quienes cumplen esta función se muestran en todas las consultas: aprobarla cambia lo que ve cualquiera.
        </p>
      )}
      {p.clase === 'AVISO' || p.cobertura?.retira ? (
        <p>{p.clase === 'AVISO' ? 'El dato' : 'La función'} va a quedar como antecedente, con la marca «descartado».</p>
      ) : (
        <Opciones
          etiqueta="Vigencia"
          valor={vigencia}
          alElegir={setVigencia}
          opciones={[
            ['POR_CONFIRMAR', 'Por confirmar: sale de un documento'],
            ['CONFIRMADO', 'Confirmado: lo comprobé con la institución'],
          ]}
        />
      )}
      {tieneContactos && (
        <Casilla
          etiqueta="Comprobé que el contacto es de la institución y no de una persona"
          marcada={institucional}
          alMarcar={setInstitucional}
        />
      )}
    </Formulario>
  )
}

function PedirDatos({ propuesta: p, alResolver }: PasoProps) {
  const { conCuenta } = useSesion()
  const [pedido, setPedido] = useState('')

  const pedirlos = async () => {
    await conCuenta(() =>
      enviar('post', '/api/v1/propuestas/{id}/pedido-de-datos', { version: p.version, pedido }, { id: p.id }),
    )
    alResolver('Pediste datos. La propuesta vuelve a la lista cuando los completen.', false)
  }

  return (
    <Formulario boton="Enviar el pedido" alEnviar={pedirlos}>
      <AreaDeTexto
        etiqueta="Qué falta"
        ayuda="Lo lee quien la envió. No escribas datos de personas."
        required
        maxLength={600}
        value={pedido}
        alEscribir={setPedido}
      />
    </Formulario>
  )
}

function Rechazar({ propuesta: p, alResolver }: PasoProps) {
  const { conCuenta } = useSesion()
  const [motivo, setMotivo] = useState('')

  const rechazar = async () => {
    await conCuenta(() =>
      enviar(
        'post',
        '/api/v1/propuestas/{id}/rechazo',
        { version: p.version, motivo: motivo as NonNullable<Propuesta['motivo']> },
        { id: p.id },
      ),
    )
    alResolver('Rechazaste la propuesta. El directorio no cambió.', false)
  }

  return (
    <Formulario boton="Rechazar la propuesta" alEnviar={rechazar}>
      <Opciones etiqueta="Motivo" valor={motivo} alElegir={setMotivo} opciones={Object.entries(NOMBRE_DE_MOTIVO)} />
      {motivo === 'DATOS_DE_UNA_PERSONA' && (
        <p className="advertencia">Se borra lo propuesto, su fuente y los mensajes. No se puede deshacer.</p>
      )}
    </Formulario>
  )
}
