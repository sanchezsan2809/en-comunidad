// Convierte los datos del MVP en el archivo que lee la API.
// Uso: node herramientas/exportar-directorio.cjs <datos.json | data.js> <salida.json> [--decisiones <json>] [--pendientes <json>]
//
// Copia solo los campos que se nombran acá y en datos-con-fuente.cjs. Los contactos y textos que pueden ser de una persona
// quedan afuera (ADR 11). En pantalla solo informa cantidades; el detalle va al archivo de pendientes, dentro de datos-reales/.
const fs = require('fs'), path = require('path');
const { parseArgs } = require('util');
const { cargarMvp, leerJson, recurserosDe } = require('./mvp.cjs');
const { RECURSEROS, Conversor, contarComoElMvp } = require('./datos-con-fuente.cjs');

const PRECISION = { municipal: 'MUNICIPAL', source: 'FUENTE', reference: 'REFERENCIA' };
const GESTION = { state: 'ESTATAL', community: 'COMUNITARIA', private: 'PRIVADA' };
const PRIVADA = path.join(__dirname, '../datos-reales') + path.sep;

// Un valor nuevo en los datos se avisa: no se descarta en silencio. El mensaje no cita ni el valor ni el nombre de la sede.
function traducir(tabla, valor, campo, id) {
  if (valor == null || valor === '') return null;
  if (!Object.hasOwn(tabla, valor)) throw new Error(`Institución ${id}: valor desconocido en ${campo}`);
  return tabla[valor];
}
const numero = v => Number.isFinite(v) ? v : null;
const texto = v => String(v ?? '').trim() || null;

// Cinco decimales son cerca de un metro: alcanza para dibujar y el archivo pesa bastante menos.
const redondear = c => typeof c[0] === 'number' ? c.slice(0, 2).map(n => Number(n.toFixed(5))) : c.map(redondear);
function geometria(localidad, g) {
  if (!['Polygon', 'MultiPolygon'].includes(g.type)) throw new Error(`Localidad ${localidad}: geometría ${g.type} no admitida`);
  return { type: g.type, coordinates: redondear(g.coordinates) };
}

function exportar(entrada, decisiones) {
  const { mvp, localidades, perimetros: geometrias } = cargarMvp(entrada);
  const conversor = new Conversor(decisiones, localidades);
  const perimetros = Object.fromEntries(geometrias.filter(([, g]) => g).map(([l, g]) => [l, geometria(l, g)]));
  const instituciones = mvp.all.map(i => {
    const { direccion, revisada, fuentes, datos } = conversor.convertir(i);
    return {
      id: String(i.id),
      nombre: i.name,
      alias: [...(i.aliases || [])],
      localidad: i.locality,
      tipo: i.category,
      direccion,
      latitud: numero(i.lat),
      longitud: numero(i.lon),
      precision: mvp.point(i) ? traducir(PRECISION, i.accuracy, 'accuracy', i.id) : null,
      // Solo el dato informado: el MVP deduce la gestión del nombre y del tipo, y eso acá no se hace (RF-10).
      gestion: i.sector === 'pending' ? null : traducir(GESTION, i.sector, 'sector', i.id),
      servicioEsencial: texto(i.networkGroup),
      necesidades: [...i.needs],
      recurseros: Object.fromEntries(recurserosDe(i)),
      revisada,
      fuentes,
      datos,
    };
  });
  conversor.decisiones.comprobarUso();
  return {
    directorio: { localidades, perimetros, recurseros: RECURSEROS, instituciones },
    pendientes: [...conversor.pendientes.values()],
    resumen: resumir(instituciones.length, Object.keys(perimetros).length, contarComoElMvp(mvp.all), conversor),
  };
}

function resumir(instituciones, perimetros, antes, { publicados, excluidos, pendientes }) {
  const fichas = c => `${c.conContacto} fichas con contacto, ${c.conMasDeUno} con más de uno, ${c.conHorario} con horario`;
  const lineas = [
    `${instituciones} instituciones y ${perimetros} perímetros`,
    `En el MVP:   ${fichas(antes)}`,
    `Publicados:  ${fichas(publicados)}. ${publicados.contactos} contactos en total`,
  ];
  for (const [tipo, nombre] of [['contacto', 'Contactos excluidos'], ['texto', 'Textos excluidos'], ['direccion', 'Direcciones excluidas']]) {
    const motivos = Object.entries(excluidos[tipo] || {});
    lineas.push(`${nombre}: ${motivos.reduce((n, [, c]) => n + c, 0)}`, ...motivos.map(([m, c]) => `  - ${m}: ${c}`));
  }
  lineas.push(`Valores distintos por revisar: ${pendientes.size}`);
  return lineas.join('\n');
}

function guardar(ruta, contenido, opciones) {
  fs.mkdirSync(path.dirname(path.resolve(ruta)), { recursive: true });
  fs.writeFileSync(ruta, JSON.stringify(contenido, null, 2) + '\n', opciones);
}

function main() {
  const { values, positionals: [entrada, salida] } = parseArgs({
    allowPositionals: true, options: { decisiones: { type: 'string' }, pendientes: { type: 'string' } },
  });
  if (!entrada || !salida) throw new Error('Uso: exportar-directorio.cjs <datos> <salida.json> [--decisiones <json>] [--pendientes <json>]');
  if (values.pendientes && !path.resolve(values.pendientes).startsWith(PRIVADA)) {
    throw new Error('Los pendientes tienen datos de personas: solo se guardan dentro de datos-reales/, que Git ignora');
  }
  if (values.pendientes && values.decisiones && path.resolve(values.pendientes) === path.resolve(values.decisiones)) {
    throw new Error('Los pendientes no pueden pisar el archivo de decisiones');
  }
  const { directorio, pendientes, resumen } = exportar(entrada, values.decisiones ? leerJson(values.decisiones) : []);
  guardar(salida, directorio);
  if (values.pendientes) guardar(values.pendientes, pendientes, { mode: 0o600 });
  console.log(resumen);
}

if (require.main === module) {
  // Sin la traza: Node muestra el código y los valores que rodean al error.
  try { main(); } catch (e) { console.error(e.message); process.exitCode = 1; }
}
module.exports = { exportar };
