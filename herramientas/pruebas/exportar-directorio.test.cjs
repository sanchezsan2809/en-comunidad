const { test } = require('node:test');
const assert = require('node:assert/strict');
const { spawnSync } = require('node:child_process');
const fs = require('node:fs'), os = require('node:os'), path = require('node:path');

const RAIZ = path.join(__dirname, '../..');
const FICTICIOS = path.join(RAIZ, 'herramientas/datos-ficticios.json');
const DECISIONES = path.join(RAIZ, 'herramientas/decisiones-ficticias.json');
// Lo que en los datos ficticios es de una persona. No puede salir por ningún lado.
const PRIVADO = /Persona Ficticia|11 0000-00/;

const carpeta = fs.mkdtempSync(path.join(os.tmpdir(), 'exportar-'));
process.on('exit', () => fs.rmSync(carpeta, { recursive: true, force: true }));
const guardar = (nombre, contenido) => {
  const ruta = path.join(carpeta, nombre);
  fs.writeFileSync(ruta, typeof contenido === 'string' ? contenido : JSON.stringify(contenido));
  return ruta;
};
const leer = ruta => JSON.parse(fs.readFileSync(ruta, 'utf8'));

/** Ejecuta el exportador como en la terminal. `cambiar` modifica una copia de los datos ficticios. */
function exportar({ cambiar, decisiones, argumentos = [] } = {}) {
  const datos = leer(FICTICIOS);
  cambiar?.(datos.institutions);
  const salida = path.join(carpeta, 'salida.json');
  fs.rmSync(salida, { force: true });
  const r = spawnSync(process.execPath, [path.join(RAIZ, 'herramientas/exportar-directorio.cjs'), guardar('datos.json', datos), salida,
    ...(decisiones ? ['--decisiones', guardar('decisiones.json', decisiones)] : []), ...argumentos], { encoding: 'utf8' });
  const directorio = fs.existsSync(salida) ? leer(salida) : null;
  assert.doesNotMatch(r.stdout + r.stderr, PRIVADO, 'la salida no cita datos de personas');
  assert.doesNotMatch(JSON.stringify(directorio), PRIVADO, 'el archivo no tiene datos de personas');
  return { codigo: r.status, pantalla: r.stdout + r.stderr, ficha: id => directorio.instituciones.find(i => i.id === String(id)), directorio };
}
const falla = (opciones, esperado) => {
  const r = exportar(opciones);
  assert.equal(r.codigo, 1);
  assert.equal(r.directorio, null, 'no deja un archivo a medias');
  assert.match(r.pantalla, esperado);
};

test('la demostración versionada es la que genera el exportador', () => {
  const { directorio } = exportar({ decisiones: leer(DECISIONES) });
  assert.deepEqual(directorio, leer(path.join(RAIZ, 'api/src/main/resources/directorio-demo.json')));
});

test('informa cantidades, antes y después de excluir', () => {
  const { pantalla } = exportar({ decisiones: leer(DECISIONES) });
  assert.match(pantalla, /En el MVP: +7 fichas con contacto, 4 con más de uno, 4 con horario/);
  assert.match(pantalla, /Publicados: +6 fichas con contacto, 3 con más de uno, 4 con horario/);
  assert.match(pantalla, /Contactos excluidos: 3/);
});

test('sin decisiones, todo queda por confirmar y los dudosos se excluyen', () => {
  const { directorio, ficha } = exportar();
  const estados = new Set(directorio.instituciones.flatMap(i => i.datos.map(d => d.vigencia.estado)));
  assert.deepEqual([...estados], ['POR_CONFIRMAR']);
  assert.ok(!ficha(12).datos.some(d => ['TELEFONO', 'CONTACTO'].includes(d.campo)));
});

test('cada dato lleva su fuente, y la fecha solo si la fuente la informa', () => {
  const { ficha } = exportar();
  const fuentes = campo => ficha(9).datos.filter(d => d.campo === campo).map(d => d.fuente);
  assert.deepEqual(fuentes('HORARIO'), [
    { nombre: 'Fuente del contacto y horarios', enlace: 'https://example.com/salita', fecha: null },
    { nombre: 'Zona Derqui', enlace: null, fecha: null },
  ]);
  assert.equal(ficha(12).datos.find(d => d.campo === 'HORARIO').fuente.fecha, '2024');
  // La fuente general de la ficha no se le atribuye a un contacto.
  assert.equal(ficha(0).datos.find(d => d.campo === 'TELEFONO').fuente, null);
});

test('una decisión corrige la clasificación y fija la vigencia', () => {
  const { ficha } = exportar({ decisiones: leer(DECISIONES) });
  const telefonos = ficha(9).datos.filter(d => d.campo === 'TELEFONO').map(d => d.vigencia);
  assert.deepEqual(telefonos, [{ estado: 'CONFIRMADO', desde: '2026-12-01' }, { estado: 'DESCARTADO', desde: null }]);
  // De un contacto mixto se publica solo el fragmento institucional.
  assert.equal(ficha(12).datos.find(d => d.campo === 'TELEFONO').valor, '0230-400-0012');
});

test('una decisión con institución gana sobre la general', () => {
  const valor = 'Lunes a viernes de 8 a 16', campo = 'Horarios';
  const { ficha } = exportar({
    cambiar: is => { is[10].data = { Horarios: valor }; },
    decisiones: [{ campo, valor, decision: 'publicar' }, { campo, valor, decision: 'excluir', institucion: 'Biblioteca Popular Horizonte (ficticia)' }],
  });
  assert.ok(!ficha(10).datos.some(d => d.campo === 'HORARIO'));
  assert.ok(ficha(9).datos.some(d => d.valor === valor));
});

test('una dirección con un dato personal no se publica', () => {
  const { ficha } = exportar({ cambiar: is => { is[3].address = 'Calle Ficticia 1, casa de Persona Ficticia'; } });
  assert.equal(ficha(3).direccion, null);
});

test('codifica los enlaces con caracteres que Java rechaza', () => {
  const { ficha } = exportar({ cambiar: is => { is[3].data = { 'Fuente pública': 'https://example.com/a b|c[1]' }; } });
  assert.equal(ficha(3).fuentes[0].enlace, 'https://example.com/a%20b%7Cc%5B1%5D');
});

test('se detiene ante lo que no conoce, sin mostrar valores', () => {
  falla({ cambiar: is => { is[3].data = { Celular: 'Persona Ficticia' }; } }, /Institución 3, campo data\.Celular/);
  falla({ cambiar: is => { is[3].data = { 'Persona Ficticia 1100000000': 'x' }; } }, /Institución 3, campo data\.:/);
  falla({ cambiar: is => { is[3].dueño = 'Persona Ficticia'; } }, /Institución 3, campo dueño/);
  falla({ cambiar: is => { is[9].resourceEntries[0].phone = '11 0000-0000'; } }, /campo resourceEntries\.phone/);
  falla({ cambiar: is => { is[9].resourceEntries[0].key = 'Persona Ficticia'; } }, /resourceEntries\.key: recursero desconocido/);
  falla({ cambiar: is => { is[3].reviewed = 'Persona Ficticia'; } }, /campo reviewed/);
  falla({ cambiar: is => { is[3].data = { 'Fuente pública': 'javascript:alert(1)' }; } }, /no es una dirección http/);
  falla({ cambiar: is => { is[3].data = { 'Contacto del recursero': '0230-400-0000' }; } }, /recursero que no incluye/);
});

test('se detiene ante una decisión que no se puede aplicar, y dice cuál', () => {
  const buena = { campo: 'Teléfono de contacto', valor: '0230-400-0009', decision: 'publicar' };
  falla({ decisiones: [buena, { ...buena, valor: 'Persona Ficticia' }] }, /no se aplican a ningún dato.*: 2$/m);
  falla({ decisiones: [{ ...buena, decision: 'fragmento', fragmento: 'Persona Ficticia' }] }, /Decisión 1: el fragmento no figura/);
  falla({ decisiones: [{ ...buena, decision: 'Persona Ficticia' }] }, /Decisión 1: tiene que ser/);
  falla({ decisiones: [{ ...buena, vigencia: { estado: 'VIGENTE' } }] }, /Decisión 1: el estado/);
  falla({ decisiones: '[{"campo": "Persona Ficticia' }, /decisiones\.json no es un JSON válido/);
});

test('una decisión sin resolver no detiene la exportación', () => {
  assert.equal(exportar({ decisiones: [{ campo: 'x', valor: 'y', decision: null }] }).codigo, 0);
});

test('los pendientes solo se guardan dentro de datos-reales/', () => {
  const pendientes = path.join(carpeta, 'pendientes.json');
  falla({ argumentos: ['--pendientes', pendientes] }, /datos-reales/);
  assert.ok(!fs.existsSync(pendientes));
});
