// Convierte los campos sueltos del MVP en datos con fuente, fecha y vigencia, y deja afuera los que pueden ser de una persona.
const { clasificarContacto, clasificarInstagram, clasificarTexto, clasificarDireccion } = require('./clasificar.cjs');
const { CLAVES_DE_RECURSERO } = require('./mvp.cjs');

const RECURSEROS = [
  { clave: 'delviso', nombre: 'Consejo Territorial Del Viso', anio: 2026 },
  { clave: 'villarosa', nombre: 'Villa Rosa, Pellegrini y Zelaya', anio: 2024 },
  { clave: 'derqui', nombre: 'Zona Derqui', anio: null },
];

// Cómo se lee cada campo de `data`. `origen` dice de dónde sale: del recursero de Del Viso, de la fuente propia de los
// contactos y horarios, o de ninguna conocida.
const CAMPOS = {
  'Teléfono institucional': { tipo: 'contacto', origen: 'contacto' },
  'Teléfono de contacto': { tipo: 'contacto', origen: 'contacto' },
  'Correo institucional': { tipo: 'contacto', origen: 'contacto' },
  'Contacto referente (flyer)': { tipo: 'contacto', origen: 'contacto' },
  'Contacto de articulación del Servicio Local': { tipo: 'contacto', origen: 'contacto', aclaracion: 'Articulación del Servicio Local' },
  'Instagram institucional': { tipo: 'instagram' },
  'Contacto del recursero': { tipo: 'contacto', origen: 'recursero' },
  'Correo del recursero': { tipo: 'contacto', origen: 'recursero' },
  'FinEs — Contacto del recursero': { tipo: 'contacto', origen: 'recursero', aclaracion: 'FinEs' },
  'Horarios': { tipo: 'texto', campo: 'HORARIO', origen: 'contacto' },
  'Horarios publicados': { tipo: 'texto', campo: 'HORARIO', origen: 'contacto' },
  'Horarios del recursero': { tipo: 'texto', campo: 'HORARIO', origen: 'recursero' },
  'Domicilio según recursero': { tipo: 'direccion', campo: 'DIRECCION', origen: 'recursero' },
  'Domicilio anterior (antecedente)': { tipo: 'direccion', campo: 'DIRECCION_ANTERIOR' },
  'Aclaración de sede': { tipo: 'texto', campo: 'ACLARACION_DE_SEDE' },
  'Función / alcance': { tipo: 'texto', campo: 'FUNCION' },
  'Población destinataria': { tipo: 'texto', campo: 'POBLACION' },
  'Actividades publicadas': { tipo: 'texto', campo: 'ACTIVIDADES' },
  'Actividades del recursero': { tipo: 'texto', campo: 'ACTIVIDADES', origen: 'recursero' },
  'Observaciones del recursero': { tipo: 'texto', campo: 'OBSERVACIONES', origen: 'recursero' },
};
const CAMPOS_DE_ENTRADA = {
  address: { tipo: 'direccion', campo: 'DIRECCION' },
  contact: { tipo: 'contacto' },
  email: { tipo: 'contacto' },
  hours: { tipo: 'texto', campo: 'HORARIO' },
  activities: { tipo: 'texto', campo: 'ACTIVIDADES' },
  notes: { tipo: 'texto', campo: 'OBSERVACIONES' },
};

// Campos que se leen en otra parte y campos que se ignoran a propósito: notas internas de la revisión, claves oficiales,
// copias de la dirección y archivos de origen. Uno que no esté en ninguna lista detiene la exportación.
const CONOCIDOS = {
  institucion: ['id', 'name', 'locality', 'category', 'address', 'lat', 'lon', 'accuracy', 'sector', 'networkGroup', 'aliases',
    'needs', 'reviewed', 'audit', 'data', 'resourceEntries', 'resourceKeys', 'resourceCoverage', 'recurseroDelViso', 'linkedLocalities',
    // Ignorados
    'declared', 'status', 'edge_m', 'venueId', 'sourceRowsDelViso'],
  data: [...Object.keys(CAMPOS), 'Fuente pública', 'Fuente complementaria', 'Fuente documental', 'Fuente del contacto y horarios',
    'Verificación del recursero', 'Vigencia de contacto y horarios',
    // Ignorados
    'Fuente territorial', 'Fuente del punto cotejado', 'Revisión documental', 'Revisión', 'Revisión territorial', 'Cotejo territorial',
    'Observaciones de verificación', 'Estado', 'Localidad', 'Localidad actual de consulta', 'Dirección', 'Dirección de consulta',
    'Dirección para Google My Maps', 'Abrir en Google Maps', 'Uso en My Maps', 'Categoría', 'Grupo de análisis', 'Clave / ID oficial',
    'CUE-anexo', 'Referencia aportada', 'Latitud', 'Longitud'],
  resourceEntries: [...Object.keys(CAMPOS_DE_ENTRADA), 'key', 'year', 'validity', 'sourceUrl',
    // Ignorados. `incorporated` es cuándo se cargó, no cuándo valía.
    'label', 'sourceFile', 'sourceRows', 'incorporated'],
};

const texto = v => String(v ?? '').trim() || null;
// Para lo aprobado a mano que la regla no reconoce, como un celular de la institución.
const tipoDeContacto = (tipo, v) => tipo === 'instagram' ? 'INSTAGRAM'
  : /^[\d\s()+./-]+$/.test(v) ? 'TELEFONO' : /^[^\s@]+@[^\s@]+$/.test(v) ? 'CORREO' : 'CONTACTO';
const falla = (id, campo, detalle) => { throw new Error(`Institución ${id}, campo ${campo}: ${detalle}`); };

function comprobarCampos(objeto, conocidos, id, donde) {
  // Un campo desconocido se nombra solo si parece un nombre de campo, no un dato mal ubicado.
  for (const k of Object.keys(objeto)) {
    if (!conocidos.includes(k)) falla(id, donde + (/@|\d{4}/.test(k) ? '' : k), 'no se sabe si se puede publicar. Agregalo a datos-con-fuente.cjs');
  }
}

function enlace(valor, id, campo) {
  if (!texto(valor)) return null;
  let url;
  try { url = new URL(texto(valor)); } catch { falla(id, campo, 'no es una dirección web válida'); }
  if (!['http:', 'https:'].includes(url.protocol)) falla(id, campo, 'no es una dirección http ni https');
  // El navegador acepta caracteres que la norma no admite sin codificar, y Java los rechaza.
  return url.href.replace(/%(?![\da-f]{2})/gi, '%25').replace(/[^\w\-.~:/?#@!$&'()*+,;=%]/g, encodeURIComponent);
}

const ESTADOS = ['CONFIRMADO', 'POR_CONFIRMAR', 'DESCARTADO'];
const FECHA = /^[12]\d{3}(-\d{2}-\d{2})?$/;

/** Correcciones hechas a mano. Los errores citan el número de la decisión, nunca el valor. */
class Decisiones {
  constructor(lista = []) {
    if (!Array.isArray(lista)) throw new Error('Las decisiones tienen que ser una lista');
    this.lista = lista.map((d, n) => {
      const mal = detalle => { throw new Error(`Decisión ${n + 1}: ${detalle}`); };
      if (!d || !texto(d.campo) || !texto(d.valor)) mal('falta el campo o el valor');
      if (![null, undefined, 'publicar', 'excluir', 'fragmento'].includes(d.decision)) mal('tiene que ser publicar, excluir o fragmento');
      if (d.decision === 'fragmento' && (!texto(d.fragmento) || !d.valor.includes(d.fragmento))) mal('el fragmento no figura tal cual en el valor');
      if (d.vigencia && !ESTADOS.includes(d.vigencia.estado)) mal('el estado de la vigencia no existe');
      if (d.vigencia?.desde != null && !FECHA.test(d.vigencia.desde)) mal('«desde» tiene que ser AAAA o AAAA-MM-DD');
      return { ...d, usada: false };
    });
  }

  /** La que nombra a la institución gana sobre la general. Una sin resolver cuenta como si no estuviera. */
  buscar(campo, valor, institucion) {
    const posibles = this.lista.filter(d => (d.decision || d.vigencia) && d.campo === campo && d.valor.trim() === valor
      && (!d.institucion || d.institucion === institucion));
    const elegida = posibles.find(d => d.institucion) ?? posibles[0];
    if (elegida) elegida.usada = true;
    return elegida;
  }

  comprobarUso() {
    const sobran = this.lista.flatMap((d, n) => (d.decision || d.vigencia) && !d.usada ? [n + 1] : []);
    if (sobran.length) throw new Error(`Estas decisiones no se aplican a ningún dato, quizás porque cambió: ${sobran.join(', ')}`);
  }
}

class Conversor {
  constructor(decisiones, localidades) {
    this.decisiones = new Decisiones(decisiones);
    // Los recurseros van primero: su nombre incluye localidades. «Derqui» es como se abrevia Presidente Derqui.
    this.lugares = [...RECURSEROS.map(r => r.nombre), 'Pte. Derqui', ...localidades, 'Derqui'];
    this.pendientes = new Map();
    this.excluidos = {};
    this.publicados = { contactos: 0, conContacto: 0, conMasDeUno: 0, conHorario: 0 };
  }

  /** Devuelve lo publicable de un valor, o null. `tipo` elige las reglas y `campo` es el nombre que tiene en el MVP. */
  revisar(tipo, campo, valor, i) {
    const v = texto(valor);
    if (!v) return null;
    const nombres = [i.name, ...(i.aliases || [])].flatMap(n => [n, n.replace(/\s*\(.*\)$/, '')]);
    const clasificar = {
      contacto: x => clasificarContacto(x, nombres),
      instagram: x => clasificarInstagram(x, nombres),
      texto: x => clasificarTexto(x, nombres, this.lugares),
      direccion: clasificarDireccion,
    }[tipo];
    const regla = clasificar(v), d = this.decisiones.buscar(campo, v, i.name);
    const vigencia = { estado: d?.vigencia?.estado ?? 'POR_CONFIRMAR', desde: d?.vigencia?.desde ?? null };
    if (d?.decision === 'excluir') return this.excluir(tipo, 'por decisión');
    if (d?.decision === 'fragmento' || d?.decision === 'publicar') {
      const elegido = d.decision === 'fragmento' ? d.fragmento.trim() : v;
      return { valor: elegido, campo: clasificar(elegido).campo ?? tipoDeContacto(tipo, elegido), vigencia };
    }
    if (regla.publicar) return { valor: v, campo: regla.campo, vigencia };
    const clave = JSON.stringify([campo, v]);
    const pendiente = this.pendientes.get(clave) ?? { campo, valor: v, motivo: regla.motivo, instituciones: 0, decision: null };
    pendiente.instituciones++;
    this.pendientes.set(clave, pendiente);
    return this.excluir(tipo, regla.motivo);
  }

  excluir(tipo, motivo) {
    const grupo = tipo === 'instagram' ? 'contacto' : tipo;
    this.excluidos[grupo] ??= {};
    this.excluidos[grupo][motivo] = (this.excluidos[grupo][motivo] || 0) + 1;
    return null;
  }

  /** Datos, fuentes y dirección publicables de una institución del MVP. */
  convertir(i) {
    const data = i.data || {}, entradas = i.resourceEntries || [], datos = [], fuentes = [];
    comprobarCampos(i, CONOCIDOS.institucion, i.id, '');
    comprobarCampos(data, CONOCIDOS.data, i.id, 'data.');
    const agregar = (tipo, nombre, valor, campo, fuente, aclaraciones) => {
      const r = this.revisar(tipo, nombre, valor, i);
      if (r) datos.push({ campo: campo ?? r.campo, valor: r.valor, fuente, vigencia: r.vigencia, aclaracion: aclaraciones.filter(Boolean).join('. ') || null });
    };
    const aclarar = (nombre, valor) => this.revisar('texto', nombre, valor, i)?.valor;

    for (const [campo, nombre] of [['Fuente pública', 'Fuente pública'], ['Fuente complementaria', 'Fuente complementaria']]) {
      if (texto(data[campo])) fuentes.push({ nombre, enlace: enlace(data[campo], i.id, `data.${campo}`), fecha: null });
    }
    const documental = aclarar('Fuente documental', data['Fuente documental']);
    if (documental) fuentes.push({ nombre: documental, enlace: null, fecha: null });

    const consejo = RECURSEROS.find(r => r.clave === 'delviso');
    const delRecursero = { nombre: consejo.nombre, enlace: null, fecha: String(consejo.anio) };
    if (i.recurseroDelViso) fuentes.push(delRecursero);
    const delContacto = texto(data['Fuente del contacto y horarios'])
      ? { nombre: 'Fuente del contacto y horarios', enlace: enlace(data['Fuente del contacto y horarios'], i.id, 'data.Fuente del contacto y horarios'), fecha: null }
      : null;
    const aclaraciones = {
      recursero: aclarar('Verificación del recursero', data['Verificación del recursero']),
      contacto: aclarar('Vigencia de contacto y horarios', data['Vigencia de contacto y horarios']),
    };
    for (const [nombre, c] of Object.entries(CAMPOS)) {
      if (!texto(data[nombre])) continue;
      if (c.origen === 'recursero' && !i.recurseroDelViso) falla(i.id, `data.${nombre}`, 'es de un recursero que no incluye a la institución');
      const fuente = c.origen === 'recursero' ? delRecursero : c.origen === 'contacto' ? delContacto : null;
      agregar(c.tipo, nombre, data[nombre], c.campo, fuente, [c.aclaracion, aclaraciones[c.origen]]);
    }

    for (const e of entradas) {
      comprobarCampos(e, CONOCIDOS.resourceEntries, i.id, 'resourceEntries.');
      if (!CLAVES_DE_RECURSERO.includes(e.key)) falla(i.id, 'resourceEntries.key', 'recursero desconocido');
      const anio = texto(e.year);
      // «Sin fecha informada» y similares quedan sin fecha.
      const fuente = { nombre: RECURSEROS.find(r => r.clave === e.key).nombre, enlace: null, fecha: /^[12]\d{3}$/.test(anio ?? '') ? anio : null };
      fuentes.push(fuente);
      const referencia = enlace(e.sourceUrl, i.id, 'resourceEntries.sourceUrl');
      if (referencia) fuentes.push({ nombre: 'Referencia de localidad', enlace: referencia, fecha: null });
      const validez = aclarar('resourceEntries.validity', e.validity);
      for (const [nombre, c] of Object.entries(CAMPOS_DE_ENTRADA)) {
        if (texto(e[nombre])) agregar(c.tipo, `resourceEntries.${nombre}`, e[nombre], c.campo, fuente, [validez]);
      }
    }
    agregar('texto', 'audit', i.audit, 'REVISION', null, []);

    const contactos = datos.filter(d => ['TELEFONO', 'CORREO', 'CONTACTO', 'INSTAGRAM'].includes(d.campo)).length;
    this.publicados.contactos += contactos;
    this.publicados.conContacto += contactos > 0;
    this.publicados.conMasDeUno += contactos > 1;
    this.publicados.conHorario += datos.some(d => d.campo === 'HORARIO');

    const revisada = texto(i.reviewed);
    if (revisada && !FECHA.test(revisada)) falla(i.id, 'reviewed', 'no es una fecha AAAA-MM-DD');
    return { direccion: this.revisar('direccion', 'address', i.address, i)?.valor ?? null, revisada, fuentes, datos };
  }
}

/** Los mismos patrones del MVP sobre los datos originales, para comparar antes de excluir. */
function contarComoElMvp(instituciones) {
  const cantidad = (i, patron, campos) => Object.entries(i.data || {}).filter(([k, v]) => patron.test(k) && v).length
    + (i.resourceEntries || []).flatMap(e => campos.filter(c => e[c])).length;
  const contactos = instituciones.map(i => cantidad(i, /tel[eé]fono|contacto|correo|email/i, ['contact', 'email']));
  return {
    conContacto: contactos.filter(n => n > 0).length,
    conMasDeUno: contactos.filter(n => n > 1).length,
    conHorario: instituciones.filter(i => cantidad(i, /horario/i, ['hours'])).length,
  };
}

module.exports = { RECURSEROS, Conversor, contarComoElMvp };
