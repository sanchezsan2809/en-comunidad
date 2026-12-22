# En Comunidad

Directorio territorial de instituciones de Pilar. A partir de una escuela u organización, muestra con quién puede articular en su localidad o hasta 5 km.

**Estado:** fase 0. Está hecha la consulta de red. Todavía no hay API, base de datos ni web nueva.

## Probarlo

Hace falta JDK 21 y Maven 3.9 o posterior.

```sh
cd api
mvn verify
```

Las pruebas usan instituciones ficticias. El directorio real no está en este repositorio porque contiene datos de contacto de personas.

## Cómo está organizado

| Carpeta | Contenido |
| --- | --- |
| `api/` | Dominio en Java, sin dependencias de framework |
| `docs/adr/` | Decisiones de arquitectura aceptadas |
| `herramientas/` | Datos ficticios y generador de casos de paridad |
| `mvp/` | Código de la versión original que se usa como referencia |

## Diseño del dominio

- **Alcance** (Strategy): `MismaLocalidad`, `RadioEnKm` y `TodoElPartido` deciden qué entra en la consulta.
- **Filtros** (Specification): tipo, necesidad y recursero se combinan con `and`, `or` y `negate`.
- **ConsultaDeRed** arma el resultado. La red esencial se devuelve siempre, sin importar alcance ni filtros.

## Paridad con el MVP

`ParidadConMvpTest` compara el dominio con las respuestas del código original. Para regenerar los casos, desde la raíz:

```sh
node herramientas/exportar-paridad.cjs herramientas/datos-ficticios.json api/src/test/resources/paridad
```

Para comparar contra el directorio real, con `data.js` guardado en `datos-reales/` (Git lo ignora):

```sh
node herramientas/exportar-paridad.cjs datos-reales/data.js datos-reales/paridad
cd api
mvn test "-Dparidad.dir=../datos-reales/paridad"
```

Las pruebas de `mvp/` necesitan `data.js` y se ejecutan desde la carpeta del MVP original.

## Origen

El MVP fue desarrollado antes de este repositorio. `mvp/` conserva sus dos archivos de lógica y sus pruebas; el resto es trabajo nuevo.
