import { useState } from 'react'
import { type Acuerdo, enviar, type Institucion } from '../api/cliente'
import { useSesion } from '../sesion'
import { hoy } from '../textos'
import { Buscador } from './Buscador'
import { AreaDeTexto, Campo, Casilla, Formulario } from './Formulario'

const INSTITUCIONAL = 'Los contactos son de las instituciones y no de una persona'

interface Props {
  institucion: Institucion
  alCargar: (acuerdo: Acuerdo) => void
}

/** Un acuerdo nuevo entre la institución de la ficha y otra del directorio. */
export function FormularioDeAcuerdo({ institucion, alCargar }: Props) {
  const { conCuenta } = useSesion()
  const [otra, setOtra] = useState<Institucion | null>(null)
  const [terminos, setTerminos] = useState<Terminos>(SIN_TERMINOS)
  const [propio, setPropio] = useState<Contacto>(SIN_CONTACTO)
  const [ajeno, setAjeno] = useState<Contacto>(SIN_CONTACTO)
  const [institucional, setInstitucional] = useState(false)

  return (
    <>
      {/* Fuera del formulario: Enter elige una institución y no envía. */}
      <div className="con-sugerencias">
        <Buscador etiqueta="Con qué institución" inicial="" alElegir={setOtra} />
      </div>
      {otra?.id === institucion.id && <p role="alert">Es la misma institución de esta ficha: elegí otra.</p>}
      {otra && otra.id !== institucion.id && (
        <Formulario
          boton="Cargar el acuerdo"
          alEnviar={async () => {
            alCargar(
              await conCuenta(() =>
                enviar('post', '/api/v1/acuerdos', {
                  partes: [
                    { institucion: institucion.id, ...propio },
                    { institucion: otra.id, ...ajeno },
                  ],
                  ...paraEnviar(terminos),
                  contactoInstitucional: institucional,
                }),
              ),
            )
          }}
        >
          <p>
            Acuerdo entre {institucion.nombre} y {otra.nombre}.
          </p>
          <CamposDeTerminos terminos={terminos} alCambiar={setTerminos} />
          <fieldset>
            <legend>Contacto en {institucion.nombre}</legend>
            <CamposDeContacto contacto={propio} alCambiar={setPropio} />
          </fieldset>
          <fieldset>
            <legend>Contacto en {otra.nombre}</legend>
            <CamposDeContacto contacto={ajeno} alCambiar={setAjeno} />
          </fieldset>
          <Casilla etiqueta={INSTITUCIONAL} marcada={institucional} alMarcar={setInstitucional} />
        </Formulario>
      )}
    </>
  )
}

export interface Terminos {
  proposito: string
  vencimiento: string
}
const SIN_TERMINOS: Terminos = { proposito: '', vencimiento: '' }

export const paraEnviar = ({ proposito, vencimiento }: Terminos) => ({ proposito, ...(vencimiento && { vencimiento }) })

/** Lo que aceptan las dos partes. */
export function CamposDeTerminos({ terminos, alCambiar }: { terminos: Terminos; alCambiar: (t: Terminos) => void }) {
  return (
    <>
      <AreaDeTexto
        etiqueta="Propósito"
        ayuda="Qué van a hacer juntas. No escribas nombres, datos de estudiantes ni la situación que originó el acuerdo."
        required
        maxLength={600}
        value={terminos.proposito}
        alEscribir={(proposito) => {
          alCambiar({ ...terminos, proposito })
        }}
      />
      <Campo
        etiqueta="Vence el (opcional)"
        ayuda="El último día en que vale. Vacío si no vence."
        type="date"
        min={hoy()}
        value={terminos.vencimiento}
        alEscribir={(vencimiento) => {
          alCambiar({ ...terminos, vencimiento })
        }}
      />
    </>
  )
}

export interface Contacto {
  cargo: string
  via: string
}
export const SIN_CONTACTO: Contacto = { cargo: '', via: '' }

export function CamposDeContacto({ contacto, alCambiar }: { contacto: Contacto; alCambiar: (c: Contacto) => void }) {
  return (
    <>
      <Campo
        etiqueta="Cargo"
        ayuda="Por ejemplo, «Dirección». Sin nombres."
        required
        maxLength={200}
        value={contacto.cargo}
        alEscribir={(cargo) => {
          alCambiar({ ...contacto, cargo })
        }}
      />
      <Campo
        etiqueta="Vía de contacto institucional"
        ayuda="Un teléfono o un correo de la institución."
        required
        maxLength={200}
        value={contacto.via}
        alEscribir={(via) => {
          alCambiar({ ...contacto, via })
        }}
      />
    </>
  )
}
