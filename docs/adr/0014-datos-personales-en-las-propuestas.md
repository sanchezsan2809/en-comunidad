# ADR 14. Datos personales en las propuestas

**Estado:** aceptada (30/12/2026). Complementa al ADR 11.

## Contexto

El ADR 11 filtra los contactos antes de que lleguen a la API. Un formulario, en cambio, deja escribir cualquier cosa: el celular de alguien, el nombre de quien atendió o un dato de un estudiante.

## Decisión

Limitar qué se pide, quién lo ve y cuánto dura, en lugar de intentar detectarlo.

- **El formulario pide solo contactos institucionales y lo explica.** También pide no escribir datos de estudiantes ni de sus familias. Si la fuente es la propia institución, pide la fecha y no con quién se habló.
- **Lo propuesto lo ven quien lo envió y quienes revisan.** Para el resto, la propuesta no existe: responde 404. No figura en ningún registro ni en la ficha hasta que se aprueba.
- **Para aprobar un contacto, quien revisa confirma que es institucional.** El servidor lo exige.
- **Al rechazar por «contiene datos de una persona»**, se borran el valor propuesto y el texto de su fuente. Quedan la fecha, quién la envió y el motivo.

Las dos últimas llegan con la revisión. La base ya admite ese borrado, y solo en una propuesta rechazada.

Alternativas descartadas:

- **Detectar nombres o celulares y rechazarlos.** Da una seguridad falsa: lo que no reconoce pasa, y un celular puede ser el institucional.
- **Guardar todo para auditar.** Conservaría justo lo que no debería estar.

## Consecuencias

- Un dato personal puede quedar en la base hasta que alguien revise la propuesta, y después en los respaldos.
- La protección depende de quien revisa.
- El servidor valida la forma y el largo, no el contenido.
