import { type ReactNode, useState } from 'react'
import { type Acuerdo, type Constancia, enviar, ErrorDeApi, type ParteDeAcuerdo } from '../api/cliente'
import { useSesion } from '../sesion'
import { hoy, NOMBRE_DE_MEDIO } from '../textos'
import { CamposDeContacto, CamposDeTerminos, paraEnviar, SIN_CONTACTO } from './FormularioDeAcuerdo'
import { Campo, Casilla, Formulario, Opciones } from './Formulario'

/** Algo que esta cuenta puede hacer con un acuerdo. */
export type Accion = { nombre: string } & (
  | { que: 'PROPONER' }
  | { que: 'BORRAR' }
  | ({ que: 'ACEPTAR' | 'RECHAZAR'; version: number } & EnNombreDe)
  | ({ que: 'CONTACTO' | 'BAJA' } & EnNombreDe)
)

interface EnNombreDe {
  institucion: ParteDeAcuerdo['institucion']
  /** Con la cuenta que la representa, o con una constancia que registra quien revisa. */
  forma: 'CUENTA' | 'CONSTANCIA'
}

interface Props {
  acuerdo: Acuerdo
  accion: Accion
  alCambiar: (acuerdo: Acuerdo, mensaje: string) => void
  alEnvejecer: (mensaje: string) => void
}

/** El formulario de una acción. Siempre hay un segundo paso: ninguna se hace con un solo clic. */
export function CambioDeAcuerdo({ acuerdo, accion, alCambiar, alEnvejecer }: Props) {
  const { conCuenta } = useSesion()
  const actual = (acuerdo.vigente ?? acuerdo.pendiente ?? acuerdo.anteriores[0]) ?? null
  const [terminos, setTerminos] = useState({ proposito: actual?.proposito ?? '', vencimiento: '' })
  const [contacto, setContacto] = useState(
    () => ('institucion' in accion && acuerdo.partes.find((p) => p.institucion.id === accion.institucion.id)?.contacto) || SIN_CONTACTO,
  )
  const [institucional, setInstitucional] = useState(false)
  const [entendida, setEntendida] = useState(false)
  const [constancia, setConstancia] = useState({ cargo: '', medio: '', fecha: '' })
  const ruta = { id: acuerdo.id }

  const hacer = async (pedido: () => Promise<Acuerdo>, mensaje: string) => {
    try {
      alCambiar(await conCuenta(pedido), mensaje)
    } catch (e) {
      if (!(e instanceof ErrorDeApi && DESACTUALIZADO.includes(e.codigo))) {
        throw e
      }
      // Otra persona se adelantó. El mensaje no va acá: al actualizar la lista, este formulario puede desaparecer.
      alEnvejecer(e.message)
    }
  }

  if (accion.que === 'PROPONER') {
    return (
      <Formulario
        boton="Proponer el cambio"
        alEnviar={() =>
          hacer(
            () => enviar('post', '/api/v1/acuerdos/{id}/versiones', paraEnviar(terminos), ruta),
            'Propusiste un cambio. Va a valer cuando lo acepten las dos instituciones.',
          )
        }
      >
        <p>Crea otra versión. Lo que está vigente no cambia hasta que la acepten las dos instituciones.</p>
        <CamposDeTerminos terminos={terminos} alCambiar={setTerminos} />
      </Formulario>
    )
  }
  if (accion.que === 'BORRAR') {
    return (
      <Formulario
        boton="Borrar los textos"
        alEnviar={() =>
          hacer(
            () => enviar('post', '/api/v1/acuerdos/{id}/borrado', undefined, ruta),
            'Borraste los textos. El acuerdo quedó dado de baja.',
          )
        }
      >
        <p className="advertencia">
          Es para cuando alguien escribió datos de una persona. Borra el propósito, los contactos y los cargos de las constancias,
          y da de baja el acuerdo. Es final.
        </p>
        <Casilla etiqueta="Entiendo que no se puede deshacer" marcada={entendida} alMarcar={setEntendida} />
      </Formulario>
    )
  }

  const { institucion, forma } = accion
  const respaldo = forma === 'CONSTANCIA' && { constancia: constancia as Constancia }
  const decision = { institucion: institucion.id, ...respaldo }
  const camposDeConstancia: ReactNode = forma === 'CONSTANCIA' && (
    <CamposDeConstancia institucion={institucion.nombre} constancia={constancia} alCambiar={setConstancia} />
  )

  switch (accion.que) {
    case 'ACEPTAR':
      return (
        <Formulario
          boton={forma === 'CUENTA' ? 'Aceptar el acuerdo' : 'Registrar la conformidad'}
          alEnviar={() =>
            hacer(
              () =>
                enviar('post', '/api/v1/acuerdos/{id}/versiones/{version}/conformidad', decision, {
                  ...ruta,
                  version: accion.version,
                }),
              'Registramos la conformidad.',
            )
          }
        >
          {forma === 'CUENTA' && <p>Aceptás la versión {accion.version} en nombre de {institucion.nombre}.</p>}
          {camposDeConstancia}
        </Formulario>
      )
    case 'RECHAZAR':
      return (
        <Formulario
          boton={forma === 'CUENTA' ? 'Rechazar la versión' : 'Registrar el rechazo'}
          alEnviar={() =>
            hacer(
              () =>
                enviar('post', '/api/v1/acuerdos/{id}/versiones/{version}/rechazo', decision, {
                  ...ruta,
                  version: accion.version,
                }),
              'Registramos el rechazo.',
            )
          }
        >
          <p>
            Se rechaza la versión {accion.version} en nombre de {institucion.nombre}. Después se puede proponer otra.
          </p>
          {camposDeConstancia}
        </Formulario>
      )
    case 'CONTACTO':
      return (
        <Formulario
          boton="Guardar el contacto"
          alEnviar={() =>
            hacer(
              () =>
                enviar(
                  'put',
                  '/api/v1/acuerdos/{id}/partes/{institucion}',
                  { ...contacto, contactoInstitucional: institucional, ...respaldo },
                  { ...ruta, institucion: institucion.id },
                ),
              'Cambiaste el contacto.',
            )
          }
        >
          <p>Es el contacto de {institucion.nombre}. No necesita la conformidad de la otra parte, que ve el cambio en el historial.</p>
          <CamposDeContacto contacto={contacto} alCambiar={setContacto} />
          <Casilla
            etiqueta="El contacto es de la institución y no de una persona"
            marcada={institucional}
            alMarcar={setInstitucional}
          />
          {camposDeConstancia}
        </Formulario>
      )
    case 'BAJA':
      return (
        <Formulario
          boton="Dar de baja el acuerdo"
          alEnviar={() =>
            hacer(() => enviar('post', '/api/v1/acuerdos/{id}/baja', decision, ruta), 'El acuerdo quedó dado de baja.')
          }
        >
          <p className="advertencia">
            Lo da de baja {institucion.nombre}, sin la conformidad de la otra parte. Es final: para volver a trabajar juntas hay que
            cargar otro acuerdo.
          </p>
          {camposDeConstancia}
          <Casilla etiqueta="Entiendo que no se puede deshacer" marcada={entendida} alMarcar={setEntendida} />
        </Formulario>
      )
  }
}

const DESACTUALIZADO = [
  'version-resuelta',
  'version-vencida',
  'version-abierta',
  'conformidad-repetida',
  'acuerdo-de-baja',
  'acuerdo-inexistente',
  'sin-permiso',
]

interface ConstanciaProps {
  institucion: string
  constancia: { cargo: string; medio: string; fecha: string }
  alCambiar: (constancia: { cargo: string; medio: string; fecha: string }) => void
}

/** Sin lugar para nombres ni adjuntos, a propósito. */
function CamposDeConstancia({ institucion, constancia, alCambiar }: ConstanciaProps) {
  return (
    <fieldset>
      <legend>Cómo lo comunicó {institucion}</legend>
      <Campo
        etiqueta="Cargo de quien lo decidió"
        ayuda="Por ejemplo, «Dirección». Sin nombres."
        required
        maxLength={200}
        value={constancia.cargo}
        alEscribir={(cargo) => {
          alCambiar({ ...constancia, cargo })
        }}
      />
      <Opciones
        etiqueta="Por qué medio"
        valor={constancia.medio}
        opciones={Object.entries(NOMBRE_DE_MEDIO)}
        alElegir={(medio) => {
          alCambiar({ ...constancia, medio })
        }}
      />
      <Campo
        etiqueta="Qué día lo decidió"
        type="date"
        required
        max={hoy()}
        value={constancia.fecha}
        alEscribir={(fecha) => {
          alCambiar({ ...constancia, fecha })
        }}
      />
    </fieldset>
  )
}
