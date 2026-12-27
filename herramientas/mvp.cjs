// Ejecuta el código del MVP con un DOM simulado. Lo comparten los dos exportadores.
const fs = require('fs'), path = require('path'), vm = require('vm');

const CLAVES_DE_RECURSERO = ['delviso', 'villarosa', 'derqui'];

/** Lee un JSON o el data.js del MVP. */
function leerJson(entrada) {
  const texto = fs.readFileSync(entrada, 'utf8').replace(/^window\.PILAR_DATA=/, '').replace(/;\s*$/, '');
  try {
    return JSON.parse(texto);
  } catch {
    // El mensaje original cita parte del contenido, que puede tener datos de personas.
    throw new Error(`${path.basename(entrada)} no es un JSON válido`);
  }
}

function cargarMvp(entrada) {
  const D = leerJson(entrada);
  const els = new Map();
  const el = id => {
    if (!els.has(id)) els.set(id, { value: '', events: {}, add() {}, addEventListener(n, f) { (this.events[n] ??= []).push(f); }, querySelectorAll: () => [], querySelector: () => null });
    return els.get(id);
  };
  const radios = ['local', '5'].map(value => ({ value, events: {}, addEventListener(n, f) { this.events[n] = f; } }));
  const document = { getElementById: el, querySelectorAll: q => q === 'input[name=scope]' ? radios : [], querySelector: q => q.includes('5') ? radios[1] : radios[0], addEventListener() {} };
  const window = { PILAR_DATA: D, matchMedia: () => ({ matches: false }), localStorage: { getItem: () => null, setItem() {} } };
  for (const f of ['app-tools.js', 'network-app.js']) {
    vm.runInNewContext(fs.readFileSync(path.join(__dirname, '../mvp', f), 'utf8'), { window, document, Option: function () {}, console, Blob, URL, setTimeout });
  }
  return { mvp: window.PILAR_TEST, localidades: D.localities.features.map(f => f.properties.Localidad), perimetros: D.localities.features.map(f => [f.properties.Localidad, f.geometry]), el, radios };
}

// Pares [recursero, localidades que ese recursero le asigna a la institución].
const recurserosDe = i => CLAVES_DE_RECURSERO
  .filter(k => (i.resourceKeys || []).includes(k) || (k === 'delviso' && i.recurseroDelViso))
  .map(k => [k, [...new Set(k === 'delviso' ? i.linkedLocalities || [] : i.resourceCoverage?.[k] || [])]]);

module.exports = { CLAVES_DE_RECURSERO, cargarMvp, leerJson, recurserosDe };
