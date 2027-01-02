import type {
  Acuerdo,
  Catalogos,
  CoberturaPropuesta,
  Constancia,
  DetalleDeVersion,
  DiferenciasDeRecorrido,
  Efector,
  GrupoDeDatos,
  HistorialDeAcuerdo,
  Institucion,
  Paso,
  Propuesta,
  Relevamiento,
  Resolucion,
  Rol,
  Situacion,
  VersionDeAcuerdo,
  Vigencia,
} from './api/cliente'

const KM = new Intl.NumberFormat('es-AR', { minimumFractionDigits: 1, maximumFractionDigits: 1 })

export function textoDeDistancia({ distanciaMetros, distanciaAproximada }: Efector): string {
  if (distanciaMetros === null) {
    return 'Ubicación pendiente'
  }
  return `${distanciaAproximada ? '≈ ' : ''}${KM.format(distanciaMetros / 1000)} km`
}

export const textoDeDireccion = (i: Institucion) => i.direccion ?? 'Dirección pendiente'

export const textoDeTematicas = (i: Institucion, catalogos: Catalogos | null) =>
  i.necesidades.map((codigo) => catalogos?.necesidades.find((n) => n.codigo === codigo)?.nombre ?? codigo).join(' · ') ||
  'Por clasificar'

/** Las funciones que forman la red esencial. Vacío si no cumple ninguna. */
export const textoDeFuncionesVisibles = (i: Institucion) =>
  i.funciones
    .filter((f) => f.siempreVisible)
    .map((f) => f.nombre)
    .join(' · ')

export const nombreDeFuncion = (codigo: string, catalogos: Catalogos | null) =>
  catalogos?.funcionesAsignables.find((f) => f.codigo === codigo)?.nombre ?? codigo

/** Sin localidades no quiere decir «todo Pilar»: quiere decir que no se sabe. */
export const textoDeTerritorio = (localidades: readonly string[]) => localidades.join(', ') || 'Territorio sin informar'

export const NOMBRE_DE_COBERTURA: Record<Relevamiento['funciones'][number]['estados'][number]['estado'], string> = {
  CUBIERTA: 'Cubierta',
  SIN_TERRITORIO: 'Territorio sin informar',
  SIN_CARGAR: 'Falta cargar',
}

export const textoDeCobertura = ({ localidades, retira }: CoberturaPropuesta) =>
  retira ? 'Deja de cumplirla' : textoDeTerritorio(localidades)

export const NOMBRE_DE_GESTION: Record<NonNullable<Institucion['gestion']>, string> = {
  ESTATAL: 'Estatal',
  COMUNITARIA: 'Comunitaria',
  PRIVADA: 'Fundación o privada',
}

export const textoDeGestion = ({ gestion }: Institucion) => (gestion ? NOMBRE_DE_GESTION[gestion] : 'Por confirmar')

export function textoDelPunto({ punto }: Institucion): string {
  if (punto === null) {
    return 'Coordenadas pendientes'
  }
  switch (punto.precision) {
    case 'MUNICIPAL':
      return 'Punto informado por el Municipio'
    case 'FUENTE':
      return 'Punto publicado en fuente'
    case 'REFERENCIA':
      return 'Referencia aproximada publicada'
    case null:
      return 'Punto publicado · precisión por confirmar'
  }
}

/** De qué respuesta depende un paso que se muestra por las dudas. */
export function textoDePregunta(pregunta: Paso['dependeDe'][number], { edad, gestion, conEquipoDeOrientacion }: Paso['condicion']) {
  switch (pregunta) {
    case 'EDAD':
      return edad === 'ADULTA' ? 'Solo si tiene 18 años o más' : 'Solo si es menor de 18 años'
    case 'GESTION':
      return `Solo si la gestión de la escuela es: ${gestion ? NOMBRE_DE_GESTION[gestion].toLowerCase() : 'por confirmar'}`
    case 'EQUIPO_DE_ORIENTACION':
      return conEquipoDeOrientacion ? 'Solo si la escuela tiene EOE' : 'Solo si la escuela no tiene EOE'
  }
}

/** Con qué certeza figura cada organismo. Que falte cargar uno no significa que no exista. */
export function textoDeResolucion({ resultado, funcion, organismos }: Resolucion, localidad: string): string {
  switch (resultado) {
    case 'EN_LA_LOCALIDAD':
      return `${funcion.nombre} para ${localidad}:`
    case 'SIN_TERRITORIO':
      return `${funcion.nombre}: no está informado qué localidades atiende. Confirmá primero si atiende ${localidad}.`
    case 'POR_RESPALDO': {
      const respaldo = organismos[0]?.cobertura
      const confirmar = respaldo?.localidades.length ? '' : ` Confirmá primero si atiende ${localidad}.`
      return `No hay ${funcion.nombre} cargado para ${localidad}. En su lugar corresponde ${respaldo?.funcion.nombre ?? 'su respaldo'}.${confirmar}`
    }
    case 'FALTA_CARGAR':
      return `Falta cargar quién cumple la función ${funcion.nombre} para ${localidad}. Puede existir aunque no figure acá.`
  }
}

export type Campo = GrupoDeDatos['campo']

export const NOMBRE_DE_CAMPO: Record<Campo, string> = {
  TELEFONO: 'Teléfono',
  CORREO: 'Correo',
  INSTAGRAM: 'Instagram',
  CONTACTO: 'Otros contactos',
  HORARIO: 'Horarios',
  DIRECCION: 'Dirección según las fuentes',
  DIRECCION_ANTERIOR: 'Dirección anterior',
  ACLARACION_DE_SEDE: 'Aclaración de la sede',
  FUNCION: 'Función y alcance',
  POBLACION: 'Población destinataria',
  ACTIVIDADES: 'Actividades',
  OBSERVACIONES: 'Observaciones',
  REVISION: 'Notas de la revisión',
}

/** Los que se pueden proponer. La API rechaza los demás. */
export const CAMPOS_PROPONIBLES: Campo[] = [
  'TELEFONO',
  'CORREO',
  'INSTAGRAM',
  'CONTACTO',
  'HORARIO',
  'DIRECCION',
  'ACLARACION_DE_SEDE',
  'POBLACION',
  'ACTIVIDADES',
]

export type Atributo = NonNullable<Propuesta['atributo']>

export const NOMBRE_DE_ATRIBUTO: Record<Atributo, string> = {
  NOMBRE: 'Nombre',
  TIPO: 'Tipo',
  LOCALIDAD: 'Localidad',
  GESTION: 'Gestión',
}

export const NOMBRE_DE_ESTADO_DE_PROPUESTA: Record<Propuesta['estado'], string> = {
  PENDIENTE: 'Pendiente de revisión',
  CON_DATOS_PEDIDOS: 'Te pidieron datos',
  APROBADA: 'Aprobada',
  RECHAZADA: 'Rechazada',
}

/** Así llama la API a la fuente que es la propia institución. */
export const CONFIRMACION = 'Confirmación de la institución'

const DE_CONTACTO: Campo[] = ['TELEFONO', 'CORREO', 'INSTAGRAM', 'CONTACTO']
export const SIN_CONTACTOS = 'Sin contactos publicados'

export const esDeContacto = ({ campo }: GrupoDeDatos) => DE_CONTACTO.includes(campo)
export const tieneContactos = (datos: readonly GrupoDeDatos[]) => datos.some(esDeContacto)

export const NOMBRE_DE_ESTADO: Record<Vigencia['estado'], string> = {
  CONFIRMADO: 'Confirmado',
  POR_CONFIRMAR: 'Por confirmar',
  DESCARTADO: 'Descartado',
}

/** «2026-12-01» pasa a «1/12/2026». Un año solo queda como está: no se le inventa un día. */
export function textoDeFecha(iso: string): string {
  const [anio, mes, dia] = iso.split('-')
  return mes && dia ? `${String(Number(dia))}/${String(Number(mes))}/${String(anio)}` : iso
}

/** «30/12/2026» pasa a «2026-12-30». Lo demás queda igual, y la API decide si vale. */
export function aIso(escrita: string): string {
  const partes = /^(\d{1,2})\/(\d{1,2})\/(\d{4})$/.exec(escrita.trim())
  return partes ? `${partes[3] ?? ''}-${(partes[2] ?? '').padStart(2, '0')}-${(partes[1] ?? '').padStart(2, '0')}` : escrita.trim()
}

/** El día de un instante, en el horario de quien usa la página. */
export const textoDeDia = (instante: string) => textoDeFecha(diaDe(new Date(instante)))

export function textoDeVigencia({ estado, desde }: Vigencia): string {
  const cuando = desde ? ` desde ${/^\d{4}$/.test(desde) ? '' : 'el '}${textoDeFecha(desde)}` : ''
  return NOMBRE_DE_ESTADO[estado] + (cuando || (estado === 'POR_CONFIRMAR' ? '' : ' · sin fecha'))
}

export function enlaceAlMapa({ punto }: Institucion): string | null {
  return punto
    ? `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(`${String(punto.latitud)},${String(punto.longitud)}`)}`
    : null
}

export const plural = (n: number, uno: string, varios: string) => `${String(n)} ${n === 1 ? uno : varios}`

/** El día de hoy como AAAA-MM-DD, en el horario de quien usa la página. */
export const hoy = () => diaDe(new Date())

function diaDe(d: Date): string {
  const dos = (n: number) => String(n).padStart(2, '0')
  return `${String(d.getFullYear())}-${dos(d.getMonth() + 1)}-${dos(d.getDate())}`
}

export const NOMBRE_DE_ROL: Record<Rol, string> = {
  CONSULTA: 'Consulta',
  REVISION: 'Revisión',
  ADMINISTRACION: 'Administración',
}

export const NOMBRE_DE_MOTIVO: Record<NonNullable<Propuesta['motivo']>, string> = {
  NO_SE_PUDO_COMPROBAR: 'No se pudo comprobar',
  YA_FIGURA: 'Ya figura en el directorio',
  NO_CORRESPONDE: 'No corresponde a este directorio',
  DATOS_DE_UNA_PERSONA: 'Contiene datos de una persona',
}

export function tituloDePropuesta({ clase, campo, atributo }: Propuesta): string {
  switch (clase) {
    case 'ALTA':
      return 'Institución nueva'
    case 'ATRIBUTO':
      return `Corrección: ${atributo ? NOMBRE_DE_ATRIBUTO[atributo] : 'dato'}`
    case 'DATO':
      return `Corrección: ${campo ? NOMBRE_DE_CAMPO[campo] : 'dato'}`
    case 'AVISO':
      return `Aviso: ${campo ? NOMBRE_DE_CAMPO[campo] : 'dato'}`
    case 'COBERTURA':
      return 'Cambio de función'
    case 'BORRADA':
      return 'Propuesta borrada'
  }
}

/** La gestión viaja con su código. Lo demás se muestra como está. */
export const textoDeValor = ({ atributo }: { atributo: string | null }, valor: string) =>
  atributo === 'GESTION' && valor in NOMBRE_DE_GESTION ? NOMBRE_DE_GESTION[valor as keyof typeof NOMBRE_DE_GESTION] : valor

/** Lo que dice el historial: un alta, una función, un atributo o un campo. */
export const nombreDeLoQueCambio = (que: string) =>
  que === 'ALTA'
    ? 'Alta de la institución'
    : (({ ...NOMBRE_DE_CAMPO, ...NOMBRE_DE_ATRIBUTO, COBERTURA: 'Función en la red' }) as Record<string, string>)[que] ?? que

export const NOMBRE_DE_SITUACION_DE_ACUERDO: Record<Acuerdo['situacion'], string> = {
  EN_CONFIRMACION: 'Falta la conformidad de las dos instituciones',
  RECHAZADO: 'Rechazado',
  VIGENTE: 'Vigente',
  POR_VENCER: 'Por vencer',
  VENCIDO: 'Vencido',
  DE_BAJA: 'Dado de baja',
}

export const NOMBRE_DE_ESTADO_DE_VERSION: Record<VersionDeAcuerdo['estado'], string> = {
  PENDIENTE: 'Pendiente',
  VIGENTE: 'Vigente',
  RECHAZADA: 'Rechazada',
  REEMPLAZADA: 'Reemplazada por otra',
}

export const NOMBRE_DE_MEDIO: Record<Constancia['medio'], string> = { NOTA: 'Nota', CORREO: 'Correo', REUNION: 'Reunión' }

export const NOMBRE_DE_CAMBIO_DE_ACUERDO: Record<HistorialDeAcuerdo['cambios'][number]['que'], string> = {
  CARGA: 'Se cargó el acuerdo',
  VERSION: 'Se propuso un cambio',
  CONFORMIDAD: 'Se aceptó',
  RATIFICACION: 'La institución ratificó su constancia',
  RECHAZO: 'Se rechazó',
  CONTACTO: 'Cambió el contacto',
  BAJA: 'Se dio de baja',
  BORRADO: 'Se borraron los textos',
}

export const textoDeConformidad = (c: VersionDeAcuerdo['conformidades'][number] | undefined) =>
  !c ? 'Falta su conformidad' : c.forma === 'CUENTA' ? 'Confirmado por la institución' : 'Confirmado por constancia'

/** Sin el cargo, si se borró. */
export const textoDeConstancia = ({ cargo, medio, fecha }: Constancia) =>
  `Constancia: ${[cargo, NOMBRE_DE_MEDIO[medio].toLowerCase(), textoDeFecha(fecha)].filter(Boolean).join(' · ')}`

export const NOMBRE_DE_ESTADO_DE_RECORRIDO: Record<Situacion['estado'], string> = {
  BORRADOR: 'Borrador',
  PUBLICADO: 'Publicada',
  RETIRADO: 'Retirada',
}

export const NOMBRE_DE_CAMBIO_DE_RECORRIDO: Record<DetalleDeVersion['cambios'][number]['que'], string> = {
  CREACION: 'Se creó',
  PUBLICACION: 'Se publicó',
  RETIRO: 'Se retiró',
}

export const NOMBRE_DE_DIFERENCIA: Record<DiferenciasDeRecorrido['pasos'][number]['que'][number], string> = {
  NUEVO: 'Nuevo',
  QUITADO: 'Se quitó',
  CAMBIADO: 'Cambió',
  MOVIDO: 'Se movió',
}

/** Cuándo corresponde un paso. Vacía si corresponde siempre. */
export const textosDeCondicion = (condicion: Paso['condicion']) => [
  ...(condicion.edad ? [textoDePregunta('EDAD', condicion)] : []),
  ...(condicion.gestion ? [textoDePregunta('GESTION', condicion)] : []),
  ...(condicion.conEquipoDeOrientacion !== null ? [textoDePregunta('EQUIPO_DE_ORIENTACION', condicion)] : []),
]
