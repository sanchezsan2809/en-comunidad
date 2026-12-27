const { test } = require('node:test');
const assert = require('node:assert/strict');
const { spawnSync } = require('node:child_process');
const fs = require('node:fs'), os = require('node:os'), path = require('node:path');

const SCRIPT = path.join(__dirname, '../decidir-contactos.mjs');
const PRIVADO = /Ficticia|0000/;

const carpeta = fs.mkdtempSync(path.join(os.tmpdir(), 'decidir-'));
process.on('exit', () => fs.rmSync(carpeta, { recursive: true, force: true }));

function ejecutar(contenido, ...opciones) {
  const ruta = path.join(carpeta, 'revision.json');
  fs.rmSync(`${ruta}.bak`, { force: true });
  fs.writeFileSync(ruta, typeof contenido === 'string' ? contenido : JSON.stringify(contenido));
  const correr = () => spawnSync(process.execPath, [SCRIPT, ruta, ...opciones], { encoding: 'utf8' });
  const r = correr();
  assert.doesNotMatch(r.stdout + r.stderr, PRIVADO, 'la pantalla no cita valores');
  return { codigo: r.status, pantalla: r.stdout + r.stderr, ruta, correr, leer: () => JSON.parse(fs.readFileSync(ruta, 'utf8')) };
}

const casos = (campo, filas) => {
  for (const [valor, esperado] of filas) {
    test(`${campo}: ${valor} → ${esperado ?? 'pendiente'}`, async () => {
      const { decidir } = await import('../decidir-contactos.mjs');
      assert.equal(decidir({ campo, valor })[0], esperado);
    });
  }
};

casos('Teléfono de contacto', [
  ['0230-400-0000', 'publicar'],
  ['11 4000-0000', 'publicar'],
  ['400-0000', 'publicar'],
  ['0230-400-0000 int. 12 (guardia)', 'publicar'],
  ['0800-000-0000', 'publicar'],
  ['11 0000-0000', 'excluir'],
  ['0230-15-400-0000', 'excluir'],
  ['+54 9 230 400-0000', 'excluir'],
  ['0230-400-0000 / 11 0000-0000', null],
  ['Persona Ficticia 0230-400-0000', null],
  ['persona ficticia 0230-400-0000', null],
  ['Pilar 0230-400-0000', null],
  ['0299-400-0000', null],
  ['Secretaría', null],
]);

casos('resourceEntries.email', [
  ['direccion@example.gob.ar', 'publicar'],
  ['persona.ficticia@example.gob.ar', null],
  ['persona.familia@example.gob.ar', null],
  ['info@example.com', null],
  ['persona.ficticia@example.com', 'excluir'],
]);

// Una decisión «publicar» se impone al filtro del exportador: acá no puede haber ninguna automática.
for (const campo of ['resourceEntries.notes', 'Observaciones del recursero', 'Horarios', 'address', 'Domicilio según recursero',
  'Instagram institucional', 'resourceEntries.validity', 'audit']) {
  casos(campo, [
    ['Domicilio: Persona Ficticia', null],
    ['Persona Ficticia 100', null],
    ['Atiende en Barrio Persona Ficticia', null],
    ['Lunes a viernes de 8 a 12', null],
  ]);
}

const LISTA = [
  { campo: 'Teléfono de contacto', valor: '0230-400-0000', decision: null },
  { campo: 'Teléfono de contacto', valor: '11 0000-0000', decision: 'publicar' },
  { campo: 'resourceEntries.notes', valor: 'Persona Ficticia 100', decision: 'excluir' },
];

test('sin --escribir solo simula', () => {
  const r = ejecutar(LISTA);
  assert.equal(r.codigo, 0);
  assert.match(r.pantalla, /Simulación/);
  assert.deepEqual(r.leer(), LISTA);
});

test('con --escribir completa lo que falta, conserva lo ya decidido y deja la primera copia', () => {
  const r = ejecutar(LISTA, '--escribir');
  assert.deepEqual(r.leer().map(e => e.decision), ['publicar', 'publicar', 'excluir']);
  assert.match(r.pantalla, /no coinciden con el criterio \(no se tocaron\): 1/);
  r.correr();
  assert.deepEqual(JSON.parse(fs.readFileSync(`${r.ruta}.bak`, 'utf8')), LISTA);
});

test('un archivo o una opción inválidos no citan el contenido', () => {
  assert.equal(ejecutar('[{"valor": "Persona Ficticia"').codigo, 1);
  assert.equal(ejecutar({ valor: 'Persona Ficticia' }).codigo, 1);
  assert.equal(ejecutar(LISTA, '--otra').codigo, 2);
});
