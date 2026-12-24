# En Comunidad

[![CI](https://github.com/sanchezsan2809/en-comunidad/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/sanchezsan2809/en-comunidad/actions/workflows/ci.yml)

Directorio territorial de instituciones de Pilar. A partir de una escuela u organización, muestra con quién puede articular en su localidad o hasta 5 km.

**Estado:** entregable 1. Están hechas la consulta de red y una API de solo lectura, y una web con buscador, filtros, listado y mapa. Falta empaquetarla. Todavía no hay base de datos ni cuentas.

## Probarlo

Hace falta JDK 21. Maven lo descarga el wrapper la primera vez.

```sh
cd api
./mvnw verify
```

En Windows, `.\mvnw.cmd verify`.

Las pruebas usan instituciones ficticias. El directorio real no está en este repositorio porque contiene datos de contacto de personas.

## Levantar la API

```sh
cd api
./mvnw spring-boot:run
```

Arranca en <http://localhost:8080> con instituciones ficticias. La documentación interactiva está en <http://localhost:8080/swagger-ui.html>.

| Ruta | Respuesta | Filtros opcionales |
| --- | --- | --- |
| `GET /api/v1/instituciones` | Listado ordenado por nombre | `q`, `localidad`, `tipo`, `necesidad`, `recursero`, `conPunto` |
| `GET /api/v1/instituciones/{id}` | Una institución | |
| `GET /api/v1/instituciones/{id}/red` | Red cercana de una institución | `alcance` (`localidad` o `radio`), `tipo`, `necesidad`, `recursero` |
| `GET /api/v1/red` | Red de una localidad o de todo el partido | `localidad`, `tipo`, `necesidad`, `recursero` |
| `GET /api/v1/catalogos` | Valores posibles de los filtros | |
| `GET /api/v1/localidades` | Perímetros en GeoJSON, `null` si no se cargaron | |

La API no publica contactos. Los errores siguen el RFC 9457 y traen un `codigo` estable: `parametro-invalido` (400), `institucion-inexistente` (404) o `sede-sin-coordenadas` (422).

### Con Docker

Cada merge a `master` publica una imagen lista para usar. Con la demostración:

```sh
docker run --rm -p 127.0.0.1:8080:8080 ghcr.io/sanchezsan2809/en-comunidad-api:latest
```

Con el directorio real, generado como se explica en la sección siguiente, desde la raíz:

```sh
docker run --rm -p 127.0.0.1:8080:8080 \
  -v "$PWD/datos-reales/directorio.json:/datos/directorio.json:ro" \
  -e ENCOMUNIDAD_DIRECTORIO_RUTA=/datos/directorio.json \
  ghcr.io/sanchezsan2809/en-comunidad-api:latest
```

El archivo se monta en solo lectura y `127.0.0.1` hace que la API solo se pueda usar desde la propia máquina. `docker pull` descarga la última versión; la etiqueta `sha-<commit corto>` fija una.

### Usar un directorio propio

Con Node.js, desde la raíz y con `data.js` guardado en `datos-reales/` (Git lo ignora):

```sh
node herramientas/exportar-directorio.cjs datos-reales/data.js datos-reales/directorio.json
cd api
ENCOMUNIDAD_DIRECTORIO_RUTA=../datos-reales/directorio.json ./mvnw spring-boot:run
```

El exportador copia una lista explícita de campos, sin contactos, y los perímetros de las localidades. Si un dato no es válido, la API no arranca y dice qué institución y qué campo corregir.

La demostración se regenera así:

```sh
node herramientas/exportar-directorio.cjs herramientas/datos-ficticios.json api/src/main/resources/directorio-demo.json
```

## Desarrollar la web

Hace falta Node 26 (`nvm use` lee la versión de `web/.nvmrc`). Con la API levantada en otra terminal:

```sh
cd web
npm ci
npm run dev
```

Abre en <http://localhost:5173> y reenvía `/api` a `http://localhost:8080`. Sin la API, muestra un aviso y los teléfonos de emergencia. El fondo del mapa viene de OpenStreetMap; las pruebas automáticas no le piden imágenes.

`npm run lint`, `npm run tipos`, `npm test` y `npm run build` hacen lo mismo que la CI.

Los tipos de la API se generan desde su contrato. Si cambia la API:

```sh
cd api && ./mvnw verify
cd ../web && npm run api:tipos
```

## Flujo de trabajo

1. Cada cambio se hace en una rama y se propone con un PR a `master`.
2. GitHub Actions ejecuta el job `verificar`: comprueba que no haya archivos de datos reales versionados y corre `./mvnw verify`.
3. El job `verificar-web` comprueba que los tipos estén al día con la API y corre lint, tipos, pruebas y compilación de la web.
4. El job `imagen` construye la imagen Docker con el jar que se acaba de probar, la levanta y comprueba que responde.
5. Con todo en verde, se hace el merge. `master` se vuelve a verificar y el job `publicar` publica esa imagen.

Dependabot propone cada semana las actualizaciones de Maven, de npm y de las acciones. Las menores llegan agrupadas; las mayores, en un PR aparte.

## Cómo está organizado

| Carpeta | Contenido |
| --- | --- |
| `api/` | Dominio en Java puro y API REST con Spring Boot |
| `web/` | Web en React y TypeScript |
| `docs/adr/` | Decisiones de arquitectura aceptadas |
| `herramientas/` | Datos ficticios y exportadores del directorio y de los casos de paridad |
| `mvp/` | Código y diseño (`mvp/diseno/`) de la versión original, que se usan como referencia |

Dentro de `api/`, las dependencias van en un solo sentido: `web` usa `directorio` y `red`, y `directorio` usa `red`.

| Paquete | Responsabilidad |
| --- | --- |
| `ar.encomunidad.red` | Dominio, sin dependencias externas |
| `ar.encomunidad.directorio` | Fichas, interfaz `Directorio` y búsqueda por texto |
| `ar.encomunidad.directorio.archivo` | Lee y valida el directorio desde un JSON |
| `ar.encomunidad.web` | Controladores, DTO y errores |

## Diseño del dominio

- **Alcance** (Strategy): `MismaLocalidad`, `RadioEnKm` y `TodoElPartido` deciden qué entra en la consulta.
- **Filtros** (Specification): tipo, necesidad y recursero se combinan con `and`, `or` y `negate`.
- **ConsultaDeRed** arma el resultado. La red esencial se devuelve siempre, sin importar alcance ni filtros.
- **Necesidad** (enum), **Localidad**, **TipoInstitucion**, **ServicioEsencial** y **Coordenada** (value objects) reemplazan los textos sueltos.

El diagrama de clases está en [`docs/diagramas/dominio.puml`](docs/diagramas/dominio.puml).

### Glosario

- **Efector:** institución que aparece en el resultado de una consulta, con su distancia al origen cuando se puede medir.
- **Recursero:** guía de recursos que agrupa instituciones y les asigna las localidades que atienden, aunque su sede esté en otra.
- **Red esencial:** servicios (por ejemplo, Niñez) que se muestran siempre, con una sede principal por servicio.
- **Alcance:** hasta dónde llega una consulta: la localidad, un radio en kilómetros o todo el partido.

### Reglas y pruebas

| RF | Regla | Test |
| --- | --- | --- |
| RF-03 | El alcance inicial es toda la localidad, sin imponer un radio. | `ConsultaDeRedTest.localidadCompleta` |
| RF-04 | Se puede ampliar a 5 km en línea recta. Las sedes sin coordenadas quedan afuera y nunca se inventa una distancia. | `ConsultaDeRedTest.radio`, `ConsultaDeRedTest.sinDistanciaInventada` |
| RF-07 | La red esencial se ve siempre, aunque exceda el alcance y los filtros. | `ConsultaDeRedTest.redEsencial`, `ConsultaDeRedTest.redEsencialSoloConRecursero` |
| RF-12 | La consulta por recursero suma las sedes externas que ese recursero asigna a la localidad de origen, sin cambiar su localidad real. | `ConsultaDeRedTest.sedeExterna` |

`ParidadConMvpTest` comprueba las cuatro reglas contra las respuestas del MVP, y `ParidadPorHttpTest` repite los casos a través de la API.

### Enum y value objects, no entidades

`Necesidad` es un enum porque el conjunto es cerrado y conocido: son las ocho del MVP, y el compilador impide usar una que no exista. `Localidad`, `TipoInstitucion` y `ServicioEsencial` no tienen identidad ni ciclo de vida propios: dos con el mismo nombre son la misma, así que son value objects inmutables que se comparan por valor. Pasarían a ser entidades solo si tuvieran datos propios que cambien con el tiempo, y hoy no los tienen.

### Decisiones de arquitectura

`docs/adr/` solo contiene decisiones aceptadas, por eso la numeración salta.

## Paridad con el MVP

`ParidadConMvpTest` compara el dominio con las respuestas del código original. Para regenerar los casos, desde la raíz:

```sh
node herramientas/exportar-paridad.cjs herramientas/datos-ficticios.json api/src/test/resources/paridad
```

Para comparar contra el directorio real, con `data.js` guardado en `datos-reales/` (Git lo ignora):

```sh
node herramientas/exportar-paridad.cjs datos-reales/data.js datos-reales/paridad
cd api
./mvnw test "-Dparidad.dir=../datos-reales/paridad"
```

Las pruebas de `mvp/` necesitan `data.js` y se ejecutan desde la carpeta del MVP original.

## Origen

El MVP fue desarrollado antes de este repositorio. `mvp/` conserva sus dos archivos de lógica y sus pruebas; el resto es trabajo nuevo.
