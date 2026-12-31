# ADR 17. Los acuerdos requieren la conformidad de ambas partes, con cuenta o por constancia

**Estado:** aceptada (31/12/2026)

## Contexto

Un acuerdo dice que dos instituciones trabajan juntas, y con qué cargo hablar en cada una. Si lo carga una sola, la otra podría figurar comprometida sin saberlo. Pero muchas instituciones no tienen cuenta, y pedirles una dejaría afuera acuerdos que existen.

## Decisión

- **Un acuerdo vale cuando lo aceptan las dos partes.** El silencio no es aceptación. Quien revisa no decide: deja constancia de lo que decidió una parte.
- **Se acepta con una cuenta que representa a la institución o por constancia:** cargo, medio y fecha, sin nombres ni adjuntos. La pantalla dice cuál de las dos fue. Si después esa institución tiene cuenta, puede ratificarla.
- **Quien representa a una parte no registra una constancia por la otra**, aunque tenga rol de revisión o administración.
- **Lo acordado no se edita.** Un cambio o una renovación es otra versión, y la anterior vale hasta la segunda conformidad. El contacto lo cambia cada parte. La baja la decide una sola y es final.
- **Es un módulo propio.** No usa las propuestas, porque ahí decide quien revisa, ni cambia el directorio.
- **Tiene su propio registro en `auditoria`,** que ven las partes y no copia los textos. Así se pueden borrar si alguien escribió datos de una persona ([ADR 14](0014-datos-personales-en-las-propuestas.md)). Borrarlos también da de baja el acuerdo.

Alternativas descartadas:

- **Exigir que ambas tengan cuenta.** Es más seguro, pero deja afuera a la mayoría.
- **Que lo apruebe quien revisa.** Comprometería a instituciones que no lo decidieron.
- **Dar por aceptado lo que nadie contesta.** Un correo que no llegó valdría como un sí.

## Consecuencias

- Una constancia vale lo que vale quien la registra: por eso se muestra distinta y queda a su nombre.
- Administración asigna qué institución representa cada cuenta, también la propia. Podría cambiarla para esquivar la regla de la constancia. El historial del acuerdo muestra quién registró cada una, pero no lo impide.
- Registra un acuerdo de trabajo. No reemplaza un convenio firmado.
