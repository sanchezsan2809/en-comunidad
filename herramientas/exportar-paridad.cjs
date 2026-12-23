// Ejecuta el código del MVP con un DOM simulado y guarda sus respuestas para compararlas con Java.
// Uso: node herramientas/exportar-paridad.cjs <datos.json | data.js> <carpeta de salida>
const fs = require('fs'), path = require('path');
const { CLAVES_DE_RECURSERO: claves, cargarMvp, recurserosDe } = require('./mvp.cjs');
const [entrada, salida] = process.argv.slice(2);
if (!entrada || !salida) { console.error('Uso: exportar-paridad.cjs <datos> <salida>'); process.exit(1); }
const { mvp, localidades, el, radios } = cargarMvp(entrada);

const fijar = (id, value) => { el(id).value = value; el(id).events.change.forEach(f => f()); };
const limpio = v => String(v ?? '').replace(/[\t\r\n]+/g, ' ');
const lista = xs => xs.map(x => x.id + '=' + (x.km == null ? '' : Math.round(x.km * 1000))).join(';');

const recurseros = i => recurserosDe(i).map(([k, ls]) => k + '=' + ls.join(',')).join(';');
const instituciones = mvp.all.map(i => [i.id, i.name, i.locality, i.category, i.lat, i.lon, i.networkGroup, i.needs.join(';'), recurseros(i)]);

const casos = [];
const registrar = (origen, alcance, recursero, necesidad) => {
  const s = mvp.getState();
  casos.push([origen, alcance, s.locality, recursero, necesidad, lista(s.results), lista(s.network), lista(s.primary)]);
};
const reiniciar = () => el('reset').events.click.forEach(f => f());
for (const i of mvp.all) {
  reiniciar();
  mvp.choose(i.id);
  registrar(i.id, 'local', '', '');
  if (mvp.point(i)) { radios[1].events.change(); registrar(i.id, '5', '', ''); }
}
const necesidades = [...new Set(mvp.all.flatMap(i => i.needs))];
for (const l of localidades) for (const r of ['', ...claves]) for (const n of ['', ...necesidades]) {
  reiniciar();
  fijar('locality', l); fijar('resource', r); fijar('need', n);
  registrar('', 'local', r, n);
}
const tsv = (cabecera, filas) => [cabecera, ...filas].map(f => f.map(limpio).join('\t')).join('\n') + '\n';
fs.mkdirSync(salida, { recursive: true });
fs.writeFileSync(path.join(salida, 'instituciones.tsv'), tsv(['id', 'nombre', 'localidad', 'tipo', 'latitud', 'longitud', 'familia', 'necesidades', 'recurseros'], instituciones));
fs.writeFileSync(path.join(salida, 'casos.tsv'), tsv(['origen', 'alcance', 'localidad', 'recursero', 'necesidad', 'efectores (id=metros)', 'red esencial', 'principales'], casos));
console.log(`${instituciones.length} instituciones y ${casos.length} casos`);
