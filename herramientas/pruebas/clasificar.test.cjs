const { test } = require('node:test');
const assert = require('node:assert/strict');
const { clasificarContacto, clasificarInstagram, clasificarTexto, clasificarDireccion } = require('../clasificar.cjs');

const NOMBRES = ['Merendero Solcito (ficticio)', 'Merendero Solcito'];
const LOCALIDADES = ['Pilar', 'Fátima', 'Villa Rosa'];

const casos = (titulo, clasificar, filas) => {
  for (const [valor, esperado] of filas) {
    test(`${titulo}: ${valor} → ${esperado ?? 'dudoso'}`, () => {
      const r = clasificar(valor);
      assert.equal(r.publicar ? r.campo ?? 'publicar' : null, esperado);
      if (!r.publicar) assert.ok(!r.motivo.includes(valor), 'el motivo no cita el valor');
    });
  }
};

casos('contacto', v => clasificarContacto(v, NOMBRES), [
  ['0230-400-0000', 'TELEFONO'],
  ['(0230) 4000000', 'TELEFONO'],
  ['02304-000000', 'TELEFONO'],
  ['+54 230 400-0000', 'TELEFONO'],
  ['0230-400-0000 / 0230-400-0001', 'TELEFONO'],
  ['0800-000-0000', 'TELEFONO'],
  ['107', 'TELEFONO'],
  ['Secretaría: 0230-400-0000 int. 12', 'CONTACTO'],
  ['0230-400-0000 / direccion@example.com', 'CONTACTO'],
  ['merendero.solcito@example.com', 'CORREO'],
  ['info@example.com', 'CORREO'],
  // Celulares y números que no dicen de quién son.
  ['0230-15-400-0000', null],
  ['+54 9 230 400-0000', null],
  ['+54 9 11 0000-0000', null],
  ['11 4000-0000', null],
  ['15-0000-0000', null],
  ['400-0000', null],
  ['0230-500-0000', null],
  ['+1 230 400 0000', null],
  ['WhatsApp 0230-400-0000', null],
  // Un solo dato dudoso deja afuera todo el valor.
  ['0230-400-0000 / 11 0000-0000', null],
  ['Persona Ficticia 0230-400-0000', null],
  ['persona ficticia 0230-400-0000', null],
  ['Dirección: Persona Ficticia, 0230-400-0000', null],
  ['Pilar 0230-400-0000', null],
  ['persona.ficticia@example.com', null],
  ['persona.direccion@example.com', null],
  ['solcito@example.com', null],
  ['Secretaría', null],
]);

casos('Instagram', v => clasificarInstagram(v, NOMBRES), [
  ['@merenderosolcito', 'INSTAGRAM'],
  ['https://www.instagram.com/merendero.solcito/', 'INSTAGRAM'],
  ['@persona.ficticia', null],
]);

casos('texto', v => clasificarTexto(v, NOMBRES, LOCALIDADES), [
  ['Lunes a viernes de 8 a 12', 'publicar'],
  ['Merienda y apoyo escolar. Consultar inscripción.', 'publicar'],
  ['Merendero Solcito funciona en Villa Rosa, partido de Pilar', 'publicar'],
  ['Actualizado el 24/11/2026', 'publicar'],
  ['Dependencia: DGCyE. Vacunación y Pediatría', 'publicar'],
  ['Pediatría: Persona Ficticia', null],
  ['Atiende Persona los lunes', null],
  ['Pilar atiende los lunes', null],
  ['Hablar con la Sra. de la puerta', null],
  ['PERSONA FICTICIA', null],
  ['Llamar al 0230 400 0000', null],
  ['Escribir a persona@example.com', null],
  ['Ver facebook.com/persona.ficticia', null],
]);

casos('dirección', clasificarDireccion, [
  ['San Ficticio 1234, entre Calle 12 y 14', 'publicar'],
  ['Ruta 8 km 50,5', 'publicar'],
  ['Casa de la Cultura, Calle Ficticia 100', 'publicar'],
  ['Calle Ficticia 100 (casa de Persona)', null],
  ['Calle Ficticia 100, familia Ficticia', null],
  ['Calle Ficticia 100 - 0230-400-0000', null],
  ['Calle Ficticia 100 11 0000 0000', null],
]);
