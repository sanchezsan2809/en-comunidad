// Decide qué contactos, textos y direcciones se pueden publicar sin identificar a una persona (ADR 11).
// Admite lo que reconoce y deja como dudoso todo lo demás: un error de la lista oculta un dato, no lo expone.
const { INSTITUCIONAL, CONECTORES, TEXTO } = require('./vocabulario.cjs');

const normalizar = t => t.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
const conjunto = palabras => new Set(palabras.map(normalizar));
const DE_CONTACTO = conjunto([...INSTITUCIONAL, ...CONECTORES]);
const DE_TEXTO = conjunto([...INSTITUCIONAL, ...CONECTORES, ...TEXTO]);
const DE_CORREO = [...conjunto(INSTITUCIONAL)].sort((a, b) => b.length - a.length);

// Vistas como palabra suelta, varias localidades son también nombres de persona (Pilar, Fátima). Las de una sola palabra
// se admiten en los textos únicamente detrás de «de» o «en», y en los contactos nunca.
const escapar = t => t.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
const quitar = (texto, frase) => texto.replace(new RegExp(`(?<![\\p{L}\\d])${escapar(frase)}(?![\\p{L}\\d])`, 'giu'), ' ');

const CORREO = /[^\s@,;:<>()/]+@[^\s@,;:<>()/]+/g;
const NUMERO = /\+?\(?\d(?:[\d\s().-]*\d)?/g;
const LINEAS_CORTAS = new Set(['100', '101', '102', '103', '107', '144', '147', '148', '911']);
const FECHA = /\b\d{4}-\d{2}-\d{2}\b|\b\d{1,2}\/\d{1,2}\/\d{4}\b/g;
const TELEFONO_EN_TEXTO = /\d(?:[\s().-]*\d){5,}/;

const publicar = campo => ({ publicar: true, campo });
const dudoso = motivo => ({ publicar: false, motivo });

/** Fijo de Pilar, 0800/0810 o línea corta. Un celular o un número sin característica puede ser de una persona. */
function esTelefonoInstitucional(texto) {
  let n = texto.replace(/\D/g, '');
  if (LINEAS_CORTAS.has(n)) return true;
  if (/^08[01]0\d{3,7}$/.test(n)) return true;
  if (texto.trim().startsWith('+')) {
    if (!n.startsWith('54')) return false;
    n = n.slice(2);
  }
  // 0230-4xxxxxx y el antiguo 02304-xxxxxx tienen los mismos diez dígitos. Con 15 o con 9 son más: quedan afuera.
  return /^0?2304\d{6}$/.test(n);
}

/** El usuario del correo o de la red social combina un área o tipo de sede con el nombre de la institución. */
function esUsuarioInstitucional(usuario, nombres) {
  const letras = normalizar(usuario).replace(/[^a-z\d]/g, '');
  const propios = nombres.map(n => normalizar(n).replace(/[^a-z\d]/g, ''));
  if (propios.includes(letras)) return true;
  let resto = letras, reconocidas = 0;
  for (const palabra of DE_CORREO) {
    if (palabra.length < 4 || !resto.includes(palabra)) continue;
    resto = resto.replace(palabra, ' ');
    reconocidas++;
  }
  return reconocidas > 0 && resto.split(/[\s\d]+/).filter(r => r && !['de', 'del', 'y'].includes(r))
    .every(r => r.length > 2 && propios.some(p => p.includes(r)));
}

function clasificarContacto(valor, nombres = []) {
  let resto = valor, correos = 0, telefonos = 0;
  for (const correo of valor.match(CORREO) || []) {
    if (!esUsuarioInstitucional(correo.split('@')[0], nombres)) return dudoso('correo que no se reconoce como institucional');
    resto = resto.replace(correo, ' ');
    correos++;
  }
  // El interno se saca antes, para que no se lea como parte del teléfono.
  resto = resto.replace(/\b(int(?:erno)?\.?)\s*\d{1,4}\b/gi, ' interno ');
  for (const numero of resto.match(NUMERO) || []) {
    if (!esTelefonoInstitucional(numero)) return dudoso('celular o número que no se reconoce como institucional');
    resto = resto.replace(numero, ' ');
    telefonos++;
  }
  for (const nombre of nombres) resto = quitar(resto, nombre);
  const palabras = resto.match(/\p{L}+/gu) || [];
  // Acá importan todas las palabras, también en minúscula.
  if (/@/.test(resto) || palabras.some(p => !DE_CONTACTO.has(normalizar(p)))) return dudoso('posible nombre de persona');
  if (!correos && !telefonos) return dudoso('sin un teléfono ni un correo reconocible');
  if (!palabras.length && !correos && telefonos) return publicar('TELEFONO');
  if (!palabras.length && correos && !telefonos) return publicar('CORREO');
  return publicar('CONTACTO');
}

function clasificarInstagram(valor, nombres = []) {
  const usuario = valor.trim().replace(/^https?:\/\/(www\.)?instagram\.com\//i, '').replace(/^@|\/$/g, '');
  return /^[\w.]+$/.test(usuario) && esUsuarioInstitucional(usuario, nombres)
    ? publicar('INSTAGRAM') : dudoso('usuario que no se reconoce como institucional');
}

/** Un nombre escrito en minúscula no se detecta: es el riesgo aceptado en el ADR 11. */
function clasificarTexto(valor, nombres = [], localidades = []) {
  if (/@|https?:|www\.|\.com\b/i.test(valor)) return dudoso('texto con un correo, un usuario o un enlace');
  let resto = valor.replace(FECHA, ' ');
  if (TELEFONO_EN_TEXTO.test(resto)) return dudoso('texto con un posible teléfono');
  for (const nombre of nombres) resto = quitar(resto, nombre);
  if (/\b(sra?|srta|dra?|lic|prof|flia)\b/i.test(resto)) return dudoso('texto con un posible nombre de persona');
  for (const localidad of localidades) {
    resto = quitar(resto, /\s/.test(localidad) ? localidad : `de ${localidad}`);
    if (!/\s/.test(localidad)) resto = quitar(resto, `en ${localidad}`);
  }
  const conMayuscula = resto.match(/(?<!\p{L})\p{Lu}\p{L}*/gu) || [];
  return conMayuscula.some(p => !DE_TEXTO.has(normalizar(p)))
    ? dudoso('texto con un posible nombre de persona') : { publicar: true };
}

/** Casi todas las calles llevan nombre de persona: solo se buscan teléfonos, correos y señales de una casa particular. */
function clasificarDireccion(valor) {
  const telefono = /\d[\d-]{5,}\d|\b0\d{2,4}[\s-]+\d{2,}|\b(?:15|11)[\s-]?\d{4}[\s-]?\d{4}\b/;
  const persona = /\b(familia|flia|sra?|srta|particular|preguntar|referente|dueñ[oa]|vecin[oa]|tel|cel|celular)\b|\bcasa de (?!la\b|el\b|los\b|las\b|cultura|desarrollo)/i;
  return /@/.test(valor) || telefono.test(valor) || persona.test(valor)
    ? dudoso('dirección con un posible dato personal') : { publicar: true };
}

module.exports = { clasificarContacto, clasificarInstagram, clasificarTexto, clasificarDireccion };
