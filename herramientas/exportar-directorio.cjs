// Convierte los datos del MVP en el archivo que lee la API.
// Uso: node herramientas/exportar-directorio.cjs <datos.json | data.js> <salida.json>
//
// Copia solo los campos que se nombran acá. `data` y `resourceEntries` tienen contactos de personas:
// no se copian enteros ni se leen.
const fs = require('fs'), path = require('path');
const { cargarMvp, recurserosDe } = require('./mvp.cjs');
const [entrada, salida] = process.argv.slice(2);
if (!entrada || !salida) { console.error('Uso: exportar-directorio.cjs <datos> <salida.json>'); process.exit(1); }

const RECURSEROS = [
  { clave: 'delviso', nombre: 'Consejo Territorial Del Viso', anio: 2026 },
  { clave: 'villarosa', nombre: 'Villa Rosa, Pellegrini y Zelaya', anio: 2024 },
  { clave: 'derqui', nombre: 'Zona Derqui', anio: null },
];
const PRECISION = { municipal: 'MUNICIPAL', source: 'FUENTE', reference: 'REFERENCIA' };
const GESTION = { state: 'ESTATAL', community: 'COMUNITARIA', private: 'PRIVADA' };

// Un valor nuevo en los datos se avisa: no se descarta en silencio. El mensaje no incluye el nombre de la sede.
function traducir(tabla, valor, campo, id) {
  if (valor == null || valor === '') return null;
  if (!Object.hasOwn(tabla, valor)) throw new Error(`Institución ${id}: valor desconocido en ${campo}: ${valor}`);
  return tabla[valor];
}
const numero = v => Number.isFinite(v) ? v : null;
const texto = v => String(v ?? '').trim() || null;

const { mvp, localidades } = cargarMvp(entrada);
const instituciones = mvp.all.map(i => ({
  id: String(i.id),
  nombre: i.name,
  alias: [...(i.aliases || [])],
  localidad: i.locality,
  tipo: i.category,
  direccion: texto(i.address),
  latitud: numero(i.lat),
  longitud: numero(i.lon),
  precision: mvp.point(i) ? traducir(PRECISION, i.accuracy, 'accuracy', i.id) : null,
  // Solo el dato informado: el MVP deduce la gestión del nombre y del tipo, y eso acá no se hace (RF-10).
  gestion: i.sector === 'pending' ? null : traducir(GESTION, i.sector, 'sector', i.id),
  servicioEsencial: texto(i.networkGroup),
  necesidades: [...i.needs],
  recurseros: Object.fromEntries(recurserosDe(i)),
}));

fs.mkdirSync(path.dirname(path.resolve(salida)), { recursive: true });
fs.writeFileSync(salida, JSON.stringify({ localidades, recurseros: RECURSEROS, instituciones }, null, 2) + '\n');
console.log(`${instituciones.length} instituciones`);
