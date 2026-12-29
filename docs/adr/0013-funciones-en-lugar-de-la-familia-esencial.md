# ADR 13. Función y Cobertura en lugar de la familia de red esencial

**Estado:** aceptada (29/12/2026)

## Contexto

La red esencial (RF-07) sale de un texto que cada institución trae del MVP: el servicio esencial al que pertenece. Admite uno solo y no dice nada más. Los referentes actuales, como Niñez, ya son funciones: lo que un organismo cumple para el resto de la red. La guía provincial que siguen las escuelas también pide funciones («el Servicio Local») y no instituciones con nombre.

## Decisión

Una institución cumple funciones. Cada `Funcion` tiene un código, un nombre y si es siempre visible. La red esencial pasa a ser las instituciones que cumplen al menos una función siempre visible.

Qué institución cumple cada función, en qué sede y para qué localidades lo dice `Cobertura`, que llega con la base de datos. Hasta entonces, `Institucion.funciones` se completa al leer el archivo: su `servicioEsencial` se convierte en una función siempre visible, con un código derivado del nombre.

Alternativas descartadas:

- **Guardar la familia en una columna.** Es más simple hoy, pero obliga a migrarla cuando una institución cumpla dos funciones o haga falta saber qué localidades atiende.
- **Usar el tipo de institución.** Dos del mismo tipo pueden cumplir funciones distintas.
- **Cambiar el formato del archivo.** Obliga a exportar de nuevo el directorio real sin agregar ningún dato.

## Consecuencias

- Marcar otra función como siempre visible es cambiar un dato, no el código.
- Una institución con varias funciones aparece una sola vez: es principal si es la primera en al menos una de las que son siempre visibles.
- El modelo suma una tabla y una relación.
- En la API, `servicioEsencial` pasa a `funciones`. No se publica una `v2` porque su único cliente es la web de este repositorio.
- Dos nombres que dan el mismo código, como «Niñez» y «NIÑEZ», no se unen solos: la API no arranca e indica la institución que hay que corregir.
