import { useEffect, useRef, useState } from 'react'
import { type BorradorDeRecorrido, type Catalogos, type DetalleDeVersion, enviar, ErrorDeApi } from '../api/cliente'
import { preguntarAntesDeSalir } from '../busqueda'
import { useSesion } from '../sesion'
import { aIso, NOMBRE_DE_GESTION, textoDeFecha } from '../textos'
import { AreaDeTexto, Campo, Formulario, Opciones } from './Formulario'

/** Como se escribe: todo es texto. Lo que no vale lo dice la API, con el número de paso. */
interface PasoEscrito {
  /** La del paso o, si es nuevo, una que solo vale en esta pantalla. */
  llave: string
  nuevo: boolean
  accion: string
  pagina: string
  edad: string
  gestion: string
  equipo: string
  destino: string
  /** Uno por renglón. */
  tenerAMano: string
}

interface CuidadoEscrito {
  llave: string
  texto: string
  pagina: string
}

interface Escrito {
  fuente: { nombre: string; enlace: string; fecha: string }
  pasos: PasoEscrito[]
  cuidados: CuidadoEscrito[]
}

const SALIR = 'Hay cambios sin guardar en el borrador. ¿Querés salir y perderlos?'
/** Otra persona cambió el borrador: lo escrito acá ya no se puede guardar. */
const CONFLICTOS = ['edicion-vencida', 'no-es-borrador']

interface Props {
  detalle: DetalleDeVersion
  catalogos: Catalogos | null
  alGuardar: (detalle: DetalleDeVersion) => void
  /** Avisa si queda algo sin guardar. */
  alCambiar: (pendiente: boolean) => void
  /** Descarta lo escrito y carga lo último. */
  alRecargar: () => void
}

export function EditorDeRecorrido({ detalle, catalogos, alGuardar, alCambiar, alRecargar }: Props) {
  const { conCuenta } = useSesion()
  const [escrito, setEscrito] = useState(() => aEscrito(detalle))
  const [guardado, setGuardado] = useState(escrito)
  const [abiertos, setAbiertos] = useState<ReadonlySet<string>>(new Set())
  const [conflicto, setConflicto] = useState(false)
  const [aviso, setAviso] = useState('')
  const [enfocar, setEnfocar] = useState<{ id: string } | null>(null)
  const nuevos = useRef(0)
  const pendiente = escrito !== guardado && JSON.stringify(escrito) !== JSON.stringify(guardado)

  useEffect(() => {
    alCambiar(pendiente)
    if (!pendiente) {
      return
    }
    const alCerrar = (e: BeforeUnloadEvent) => {
      e.preventDefault()
    }
    window.addEventListener('beforeunload', alCerrar)
    const dejar = preguntarAntesDeSalir(() => window.confirm(SALIR))
    return () => {
      window.removeEventListener('beforeunload', alCerrar)
      dejar()
    }
  }, [pendiente, alCambiar])

  // Al mover o quitar, el navegador puede perder el foco.
  useEffect(() => {
    if (enfocar) {
      document.getElementById(enfocar.id)?.focus()
    }
  }, [enfocar])

  const { fuente, pasos, cuidados } = escrito
  const cambiarPasos = (otros: PasoEscrito[]) => {
    setEscrito({ ...escrito, pasos: otros })
  }
  const cambiarPaso = (llave: string, cambios: Partial<PasoEscrito>) => {
    cambiarPasos(pasos.map((p) => (p.llave === llave ? { ...p, ...cambios } : p)))
  }
  const cambiarCuidado = (llave: string, cambios: Partial<CuidadoEscrito>) => {
    setEscrito({ ...escrito, cuidados: cuidados.map((c) => (c.llave === llave ? { ...c, ...cambios } : c)) })
  }
  const llaveNueva = () => `nuevo-${String((nuevos.current += 1))}`

  const mover = (lugar: number, hacia: -1 | 1) => {
    const otros = [...pasos]
    const [paso] = otros.splice(lugar, 1)
    if (!paso || lugar + hacia < 0 || lugar + hacia > otros.length) {
      return
    }
    otros.splice(lugar + hacia, 0, paso)
    cambiarPasos(otros)
    setAviso(`El paso ${String(lugar + 1)} ahora es el ${String(lugar + hacia + 1)}.`)
    setEnfocar({ id: `${hacia === -1 ? 'subir' : 'bajar'}-${paso.llave}` })
  }

  const alternar = (llave: string) => {
    const otros = new Set(abiertos)
    if (!otros.delete(llave)) {
      otros.add(llave)
    }
    setAbiertos(otros)
  }

  const guardar = async () => {
    setAviso('')
    try {
      const nuevo = await conCuenta(() =>
        enviar('put', '/api/v1/recorridos/versiones/{id}', aBorrador(escrito, detalle.edicion), { id: detalle.version.id }),
      )
      const loGuardado = aEscrito(nuevo)
      setEscrito(loGuardado)
      setGuardado(loGuardado)
      setConflicto(false)
      setAviso('Guardaste el borrador.')
      alGuardar(nuevo)
    } catch (e) {
      setConflicto(e instanceof ErrorDeApi && CONFLICTOS.includes(e.codigo))
      throw e
    }
  }

  return (
    <>
      <Formulario boton="Guardar el borrador" alEnviar={guardar}>
        <p className="advertencia">
          No escribas nombres ni datos de personas. Una vez publicado, el texto ya no se puede cambiar ni borrar.
        </p>
        <section aria-labelledby="titulo-de-fuente" className="parte-del-editor">
          <h3 id="titulo-de-fuente">Fuente</h3>
          <AreaDeTexto
            etiqueta="Nombre de la guía"
            maxLength={500}
            value={fuente.nombre}
            alEscribir={(nombre) => {
              setEscrito({ ...escrito, fuente: { ...fuente, nombre } })
            }}
          />
          <Campo
            etiqueta="Enlace (opcional)"
            inputMode="url"
            value={fuente.enlace}
            alEscribir={(enlace) => {
              setEscrito({ ...escrito, fuente: { ...fuente, enlace } })
            }}
          />
          <Campo
            etiqueta="Fecha o año (opcional)"
            ayuda="Por ejemplo, 2023 o 30/12/2023."
            value={fuente.fecha}
            alEscribir={(fecha) => {
              setEscrito({ ...escrito, fuente: { ...fuente, fecha } })
            }}
          />
        </section>
        <section aria-labelledby="titulo-de-pasos" className="parte-del-editor">
          <h3 id="titulo-de-pasos" tabIndex={-1}>
            Pasos
          </h3>
          <ol className="pasos-del-editor">
            {pasos.map((p, i) => (
              <li key={p.llave}>
                <h4 id={`paso-${p.llave}`}>
                  {i + 1}. {p.accion || 'Sin completar'}
                </h4>
                <div className="popup-actions">
                  <button
                    type="button"
                    className="save-effector"
                    aria-expanded={abiertos.has(p.llave)}
                    aria-label={`Editar el paso ${String(i + 1)}`}
                    onClick={() => {
                      alternar(p.llave)
                    }}
                  >
                    Editar
                  </button>
                  {/* Sin `disabled`: el foco se perdería al llegar a un extremo. */}
                  <button
                    type="button"
                    id={`subir-${p.llave}`}
                    className="save-effector"
                    aria-disabled={i === 0}
                    aria-label={`Subir el paso ${String(i + 1)}`}
                    onClick={() => {
                      mover(i, -1)
                    }}
                  >
                    Subir
                  </button>
                  <button
                    type="button"
                    id={`bajar-${p.llave}`}
                    className="save-effector"
                    aria-disabled={i === pasos.length - 1}
                    aria-label={`Bajar el paso ${String(i + 1)}`}
                    onClick={() => {
                      mover(i, 1)
                    }}
                  >
                    Bajar
                  </button>
                  <button
                    type="button"
                    className="save-effector"
                    aria-label={`Quitar el paso ${String(i + 1)}`}
                    onClick={() => {
                      cambiarPasos(pasos.filter((otro) => otro !== p))
                      setAviso(`Quitaste el paso ${String(i + 1)}.`)
                      setEnfocar({ id: 'titulo-de-pasos' })
                    }}
                  >
                    Quitar
                  </button>
                </div>
                {abiertos.has(p.llave) && (
                  <div role="group" aria-labelledby={`paso-${p.llave}`} className="parte-del-editor">
                    <CamposDelPaso
                      paso={p}
                      detalle={detalle}
                      catalogos={catalogos}
                      alCambiar={(cambios) => {
                        cambiarPaso(p.llave, cambios)
                      }}
                    />
                  </div>
                )}
              </li>
            ))}
          </ol>
          <button
            type="button"
            className="save-effector"
            onClick={() => {
              const llave = llaveNueva()
              cambiarPasos([...pasos, { ...PASO_VACIO, llave }])
              setAbiertos(new Set([...abiertos, llave]))
            }}
          >
            Agregar un paso
          </button>
        </section>
        <section aria-labelledby="titulo-de-cuidados" className="parte-del-editor">
          <h3 id="titulo-de-cuidados" tabIndex={-1}>
            Cuidados
          </h3>
          <p className="small">Se ven durante todo el recorrido, antes de los pasos.</p>
          {cuidados.map((c, i) => (
            <div key={c.llave} role="group" aria-label={`Cuidado ${String(i + 1)}`} className="parte-del-editor">
              <AreaDeTexto
                etiqueta={`Cuidado ${String(i + 1)}`}
                maxLength={500}
                value={c.texto}
                alEscribir={(texto) => {
                  cambiarCuidado(c.llave, { texto })
                }}
              />
              <Pagina
                valor={c.pagina}
                alEscribir={(pagina) => {
                  cambiarCuidado(c.llave, { pagina })
                }}
              />
              <button
                type="button"
                className="save-effector"
                onClick={() => {
                  setEscrito({ ...escrito, cuidados: cuidados.filter((otro) => otro !== c) })
                  setAviso(`Quitaste el cuidado ${String(i + 1)}.`)
                  setEnfocar({ id: 'titulo-de-cuidados' })
                }}
              >
                Quitar el cuidado {i + 1}
              </button>
            </div>
          ))}
          <button
            type="button"
            className="save-effector"
            onClick={() => {
              setEscrito({ ...escrito, cuidados: [...cuidados, { llave: llaveNueva(), texto: '', pagina: '' }] })
            }}
          >
            Agregar un cuidado
          </button>
        </section>
        {pendiente && <p className="pending-badge">Hay cambios sin guardar</p>}
      </Formulario>
      <p role="status">{aviso}</p>
      {conflicto && (
        <div className="aviso">
          <p>Lo que escribiste sigue en pantalla: copialo si lo necesitás antes de cargar lo último.</p>
          <button type="button" className="save-effector" onClick={alRecargar}>
            Descartar lo mío y cargar lo último
          </button>
        </div>
      )}
    </>
  )
}

interface CamposProps {
  paso: PasoEscrito
  detalle: DetalleDeVersion
  catalogos: Catalogos | null
  alCambiar: (cambios: Partial<PasoEscrito>) => void
}

function CamposDelPaso({ paso, detalle, catalogos, alCambiar }: CamposProps) {
  // Si no llegó el catálogo, las que ya usa el recorrido alcanzan para no perder lo elegido.
  const funciones = catalogos?.funcionesAsignables ?? detalle.pasos.flatMap((p) => (p.destino ? [p.destino] : []))
  return (
    <>
      <AreaDeTexto
        etiqueta="Acción"
        maxLength={500}
        value={paso.accion}
        alEscribir={(accion) => {
          alCambiar({ accion })
        }}
      />
      <Pagina
        valor={paso.pagina}
        alEscribir={(pagina) => {
          alCambiar({ pagina })
        }}
      />
      <Opciones
        etiqueta="Según la edad"
        ninguna="Siempre"
        valor={paso.edad}
        opciones={[
          ['MENOR_DE_18', 'Solo si es menor de 18 años'],
          ['ADULTA', 'Solo si tiene 18 años o más'],
        ]}
        alElegir={(edad) => {
          alCambiar({ edad })
        }}
      />
      <Opciones
        etiqueta="Según la gestión de la escuela"
        ninguna="Siempre"
        valor={paso.gestion}
        opciones={Object.entries(NOMBRE_DE_GESTION)}
        alElegir={(gestion) => {
          alCambiar({ gestion })
        }}
      />
      <Opciones
        etiqueta="Según si hay EOE"
        ninguna="Siempre"
        valor={paso.equipo}
        opciones={[
          ['SI', 'Solo si la escuela tiene EOE'],
          ['NO', 'Solo si la escuela no tiene EOE'],
        ]}
        alElegir={(equipo) => {
          alCambiar({ equipo })
        }}
      />
      <Opciones
        etiqueta="A quién recurrir"
        ninguna="A nadie"
        valor={paso.destino}
        opciones={[...new Map(funciones.map((f) => [f.codigo, f.nombre]))]}
        alElegir={(destino) => {
          alCambiar({ destino })
        }}
      />
      <AreaDeTexto
        etiqueta="Qué tener a mano (opcional)"
        ayuda="Uno por renglón. Se muestra como una lista: no es un campo para completar."
        rows={4}
        value={paso.tenerAMano}
        alEscribir={(tenerAMano) => {
          alCambiar({ tenerAMano })
        }}
      />
    </>
  )
}

function Pagina({ valor, alEscribir }: { valor: string; alEscribir: (valor: string) => void }) {
  return <Campo etiqueta="Página impresa de la guía" inputMode="numeric" maxLength={4} value={valor} alEscribir={alEscribir} />
}

const PASO_VACIO: PasoEscrito = {
  llave: '',
  nuevo: true,
  accion: '',
  pagina: '',
  edad: '',
  gestion: '',
  equipo: '',
  destino: '',
  tenerAMano: '',
}

function aEscrito({ fuente, pasos, cuidados, edicion }: DetalleDeVersion): Escrito {
  return {
    fuente: { nombre: fuente.nombre, enlace: fuente.enlace ?? '', fecha: fuente.fecha ? textoDeFecha(fuente.fecha) : '' },
    pasos: pasos.map(({ clave, accion, pagina, condicion: c, destino, tenerAMano }) => ({
      llave: clave,
      nuevo: false,
      accion,
      pagina: String(pagina),
      edad: c.edad ?? '',
      gestion: c.gestion ?? '',
      equipo: c.conEquipoDeOrientacion === null ? '' : c.conEquipoDeOrientacion ? 'SI' : 'NO',
      destino: destino?.codigo ?? '',
      tenerAMano: tenerAMano.join('\n'),
    })),
    cuidados: cuidados.map((c, i) => ({ llave: `${String(edicion)}-${String(i)}`, texto: c.texto, pagina: String(c.pagina) })),
  }
}

type PasoNuevo = BorradorDeRecorrido['pasos'][number]

function aBorrador({ fuente, pasos, cuidados }: Escrito, edicion: number): BorradorDeRecorrido {
  return {
    edicion,
    fuente: { nombre: fuente.nombre, enlace: fuente.enlace, fecha: aIso(fuente.fecha) },
    pasos: pasos.map((p) => ({
      ...(!p.nuevo && { clave: p.llave }),
      accion: p.accion,
      pagina: aPagina(p.pagina),
      condicion: {
        edad: (p.edad || null) as NonNullable<PasoNuevo['condicion']>['edad'],
        gestion: (p.gestion || null) as NonNullable<PasoNuevo['condicion']>['gestion'],
        conEquipoDeOrientacion: p.equipo ? p.equipo === 'SI' : null,
      },
      ...(p.destino && { destino: p.destino }),
      tenerAMano: p.tenerAMano.split('\n').filter((t) => t.trim()),
    })),
    cuidados: cuidados.map((c) => ({ texto: c.texto, pagina: aPagina(c.pagina) })),
  }
}

/** Lo que no es un número va como 0: la API responde en qué paso falta la página. */
const aPagina = (escrita: string) => (/^\d+$/.test(escrita.trim()) ? Number(escrita) : 0)
