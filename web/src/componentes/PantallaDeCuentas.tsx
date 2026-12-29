import { useCallback, useEffect, useRef, useState } from 'react'
import { type CuentaConClave, enviar, type Institucion, pedir, type Rol, type Usuario } from '../api/cliente'
import { mensajeDe, useSesion } from '../sesion'
import { NOMBRE_DE_ROL, plural } from '../textos'
import { Buscador } from './Buscador'
import { Campo, Formulario } from './Formulario'

/** Alta y gestión de cuentas. Lo que se ve acá no decide nada: los permisos los comprueba la API en cada pedido. */
export function PantallaDeCuentas({ alVolver }: { alVolver: () => void }) {
  const { usuario, conCuenta, pedirIngreso } = useSesion()
  const [cuentas, setCuentas] = useState<Usuario[] | null>(null)
  const [error, setError] = useState('')
  const [nueva, setNueva] = useState<CuentaConClave | null>(null)
  const titulo = useRef<HTMLHeadingElement>(null)
  const puede = usuario?.rol === 'ADMINISTRACION' && !usuario.debeCambiarClave

  useEffect(() => {
    titulo.current?.focus()
  }, [])

  const cargar = useCallback(async () => {
    try {
      const { usuarios } = await conCuenta(() => pedir('/api/v1/usuarios'))
      setCuentas(usuarios)
      setError('')
    } catch (e) {
      setError(mensajeDe(e))
    }
  }, [conCuenta])

  useEffect(() => {
    if (puede) {
      // eslint-disable-next-line react-hooks/set-state-in-effect -- El estado cambia al llegar la respuesta.
      void cargar()
    }
    // También al volver a ingresar, si la sesión había vencido.
  }, [usuario, puede, cargar])

  const alCambiar = (resultado: CuentaConClave) => {
    setNueva(resultado.claveTemporal === null ? null : resultado)
    void cargar()
  }

  const descartar = () => {
    setNueva(null)
    titulo.current?.focus()
  }

  return (
    <main className="cuentas">
      <button type="button" className="light-button" onClick={alVolver}>
        Volver al directorio
      </button>
      <h1 ref={titulo} tabIndex={-1}>
        Cuentas
      </h1>
      {usuario === null && (
        <>
          <p>Para gestionar las cuentas hay que ingresar.</p>
          <button type="button" className="save-effector" onClick={pedirIngreso}>
            Ingresar con una cuenta
          </button>
        </>
      )}
      {usuario && !puede && (
        <p>{usuario.debeCambiarClave ? 'Antes, cambiá tu clave temporal.' : 'Esta pantalla es solo para administración.'}</p>
      )}
      {error && (
        <div className="aviso" role="alert">
          <p>{error}</p>
          <button type="button" className="save-effector" onClick={() => void cargar()}>
            Volver a intentar
          </button>
        </div>
      )}
      {nueva && <ClaveTemporal cuenta={nueva} alListo={descartar} />}
      {puede && (
        <>
          <Alta alCrear={alCambiar} />
          <section aria-labelledby="titulo-de-cuentas">
            <h2 id="titulo-de-cuentas">{cuentas ? plural(cuentas.length, 'cuenta', 'cuentas') : 'Cargando cuentas…'}</h2>
            <ul className="lista-de-cuentas">
              {cuentas?.map((c) => (
                <Cuenta key={c.id} cuenta={c} esPropia={c.id === usuario.id} alCambiar={alCambiar} />
              ))}
            </ul>
          </section>
        </>
      )}
    </main>
  )
}

function Alta({ alCrear }: { alCrear: (cuenta: CuentaConClave) => void }) {
  const { conCuenta } = useSesion()
  const [correo, setCorreo] = useState('')
  const [rol, setRol] = useState<Rol>('CONSULTA')
  const [institucion, setInstitucion] = useState<Representada | null>(null)

  const crear = async () => {
    alCrear(await conCuenta(() => enviar('post', '/api/v1/usuarios', { correo, rol, institucion: institucion?.id ?? null })))
    setCorreo('')
    setRol('CONSULTA')
    setInstitucion(null)
  }

  return (
    <section aria-labelledby="titulo-de-alta">
      <h2 id="titulo-de-alta">Crear una cuenta</h2>
      <Formulario boton="Crear la cuenta" alEnviar={crear}>
        <Campo etiqueta="Correo" type="email" autoComplete="off" required value={correo} alEscribir={setCorreo} />
        <ElegirRol valor={rol} alElegir={setRol} />
        <ElegirInstitucion elegida={institucion} alElegir={setInstitucion} />
      </Formulario>
    </section>
  )
}

function ElegirRol({ valor, alElegir }: { valor: Rol; alElegir: (rol: Rol) => void }) {
  return (
    <label>
      Rol
      <select
        value={valor}
        onChange={(e) => {
          alElegir(e.target.value as Rol)
        }}
      >
        {Object.entries(NOMBRE_DE_ROL).map(([rol, nombre]) => (
          <option key={rol} value={rol}>
            {nombre}
          </option>
        ))}
      </select>
    </label>
  )
}

type Representada = Pick<Institucion, 'id' | 'nombre'>

function ElegirInstitucion(props: { elegida: Representada | null; alElegir: (institucion: Representada | null) => void }) {
  const { elegida, alElegir } = props
  return elegida ? (
    <p>
      Representa a <strong>{elegida.nombre}</strong>.{' '}
      <button
        type="button"
        className="save-effector"
        onClick={() => {
          alElegir(null)
        }}
      >
        Quitar la institución
      </button>
    </p>
  ) : (
    <div>
      <Buscador etiqueta="Institución que representa (opcional)" inicial="" alElegir={alElegir} />
    </div>
  )
}

function Cuenta(props: { cuenta: Usuario; esPropia: boolean; alCambiar: (cuenta: CuentaConClave) => void }) {
  const { cuenta, esPropia, alCambiar } = props
  const { conCuenta } = useSesion()
  const [editando, setEditando] = useState(false)
  const [rol, setRol] = useState(cuenta.rol)
  const [institucion, setInstitucion] = useState<Representada | null>(cuenta.institucion)
  const [error, setError] = useState('')
  const editar = useRef<HTMLButtonElement>(null)

  const cambiar = async (cambio: { rol?: Rol; activo?: boolean; generarClave?: boolean; institucion?: string | null }) => {
    alCambiar(await conCuenta(() => enviar('patch', '/api/v1/usuarios/{id}', cambio, { id: cuenta.id })))
  }

  const alTocar = async (cambio: { activo?: boolean; generarClave?: boolean }) => {
    setError('')
    try {
      await cambiar(cambio)
    } catch (e) {
      setError(mensajeDe(e))
    }
  }

  const guardar = async () => {
    await cambiar({ rol, institucion: institucion?.id ?? null })
    setEditando(false)
    editar.current?.focus()
  }

  return (
    <li>
      <h3 className="correo">{cuenta.correo}</h3>
      <span className="result-meta">
        {NOMBRE_DE_ROL[cuenta.rol]}
        {cuenta.institucion && ` · Representa a ${cuenta.institucion.nombre}`}
        {esPropia && ' · Es tu cuenta'}
      </span>
      {!cuenta.activo && <span className="pending-badge">Desactivada: no puede ingresar</span>}
      {cuenta.activo && cuenta.debeCambiarClave && <span className="pending-badge">Todavía no cambió la clave temporal</span>}
      <div className="popup-actions">
        <button
          ref={editar}
          type="button"
          className="save-effector"
          aria-expanded={editando}
          aria-label={`Cambiar rol o institución de ${cuenta.correo}`}
          onClick={() => {
            setRol(cuenta.rol)
            setInstitucion(cuenta.institucion)
            setEditando(!editando)
          }}
        >
          Cambiar rol o institución
        </button>
        <button
          type="button"
          className="save-effector"
          aria-label={`Generar otra clave para ${cuenta.correo}`}
          onClick={() => void alTocar({ generarClave: true })}
        >
          Generar otra clave
        </button>
        <button
          type="button"
          className="save-effector"
          aria-label={`${cuenta.activo ? 'Desactivar' : 'Activar'} ${cuenta.correo}`}
          onClick={() => void alTocar({ activo: !cuenta.activo })}
        >
          {cuenta.activo ? 'Desactivar' : 'Activar'}
        </button>
      </div>
      {error && (
        <p className="aviso" role="alert">
          {error}
        </p>
      )}
      {editando && (
        <Formulario boton="Guardar" alEnviar={guardar}>
          <ElegirRol valor={rol} alElegir={setRol} />
          <ElegirInstitucion elegida={institucion} alElegir={setInstitucion} />
          <p className="small">Si cambia el rol, se cierran sus sesiones.</p>
        </Formulario>
      )}
    </li>
  )
}

/** Es la única vez que se ve: por eso queda en pantalla hasta que se la descarta. */
function ClaveTemporal({ cuenta, alListo }: { cuenta: CuentaConClave; alListo: () => void }) {
  const seccion = useRef<HTMLElement>(null)

  useEffect(() => {
    seccion.current?.focus()
  }, [cuenta])

  return (
    <section ref={seccion} className="aviso" tabIndex={-1} aria-label="Clave temporal">
      <p>
        Clave temporal de <strong className="correo">{cuenta.usuario.correo}</strong>:{' '}
        <code className="clave">{cuenta.claveTemporal}</code>
      </p>
      <p>No se vuelve a mostrar y no se envía por correo: pasásela por un medio seguro. Al ingresar tendrá que cambiarla.</p>
      <button type="button" className="save-effector" onClick={alListo}>
        Ya la anoté
      </button>
    </section>
  )
}
