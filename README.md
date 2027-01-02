# En Comunidad

[![CI](https://github.com/sanchezsan2809/en-comunidad/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/sanchezsan2809/en-comunidad/actions/workflows/ci.yml)

Directorio territorial de instituciones de Pilar. A partir de una escuela u organización, muestra con quién puede articular en su localidad o hasta 5 km.

![Red cercana de una escuela ficticia, con el mapa y el radio de 5 km](docs/captura.png)

**Estado:** entregables 1, 2, 3 y 5 completos. Los dos primeros son la consulta de red, una API de solo lectura y una web con buscador, filtros, listado y mapa, fichas con contactos, fuentes y vigencia, y una selección que se descarga y se imprime. En el tercero, el directorio pasa a PostgreSQL y se corrige con propuestas que otra cuenta revisa, con su historial. En el quinto se [consulta qué hacer ante una situación](#qué-hacer-ante-una-situación), se registran [acuerdos entre instituciones](#acuerdos-entre-instituciones) y se [mantienen los recorridos](#mantener-los-recorridos) desde la web. El cuarto está empezado: las funciones ya tienen territorio y se ve [qué falta relevar](#qué-falta-relevar). Todo listo para usar con Docker. Todavía no hay un servidor público.

## Usarlo

Con Docker, desde la raíz del repositorio:

```sh
docker compose up
```

Abre en <http://localhost:8080> con instituciones ficticias. Para traer la última versión publicada, `docker compose pull`.

El directorio se carga la primera vez y queda en un volumen de Docker: reiniciar conserva los datos.

Estas variables cambian el comportamiento:

| Variable | Para qué | Por defecto |
| --- | --- | --- |
| `ENCOMUNIDAD_DIRECTORIO` | Ruta de un [directorio propio](#usar-un-directorio-propio). Se lee una sola vez, con la base vacía | La demostración |
| `ENCOMUNIDAD_ESCUCHA` | Dirección en la que escucha la web | `127.0.0.1`: solo la propia máquina |
| `ENCOMUNIDAD_BASE_CLAVE` | Clave de PostgreSQL, que no publica ningún puerto. Se fija al crear el volumen: cambiarla después impide conectarse | `encomunidad` |
| `ENCOMUNIDAD_ADMIN_CORREO` y `ENCOMUNIDAD_ADMIN_CLAVE` | La [primera cuenta](#cuentas). Se usan una sola vez, si no hay ninguna | Sin cuentas |
| `ENCOMUNIDAD_SESION` | Cuánto dura una sesión sin uso | `2h` |
| `ENCOMUNIDAD_COOKIE_SEGURA` | `true` si se entra por HTTPS | `false`. Fuera de Compose, `true` |

Por ejemplo, con el directorio real:

```sh
ENCOMUNIDAD_DIRECTORIO=./datos-reales/directorio.json docker compose up
```

Si ya habías levantado la demostración, la base no está vacía y sigue mostrando la demostración: hay que [cargar de nuevo](#cargar-un-directorio-nuevo).

### Cuentas

Consultar no pide cuenta. Para crear la primera, de administración, levantá una vez con:

```sh
ENCOMUNIDAD_ADMIN_CORREO=vos@example.com ENCOMUNIDAD_ADMIN_CLAVE='una frase bien larga' docker compose up
```

No hay credenciales por defecto. La clave tiene que tener al menos 12 caracteres, y hay que cambiarla al ingresar. Después las variables no hacen falta.

Desde «Mi cuenta», administración crea las demás. Cada una recibe una clave temporal que se ve una sola vez: el sistema no envía correos. Si alguien se la olvida, administración genera otra.

| Rol | Qué puede |
| --- | --- |
| Consulta | Lo mismo que sin cuenta y, además, [proponer cambios](#proponer-un-cambio) y ver los [acuerdos](#acuerdos-entre-instituciones). Si representa a una institución, decide sobre los suyos |
| Revisión | Además, [revisar las propuestas](#revisar-una-propuesta), ver el historial de cada ficha y registrar constancias en los acuerdos |
| Administración | Además, gestionar las cuentas y [mantener los recorridos](#mantener-los-recorridos) |

**En una red local, sin HTTPS, la clave viaja sin cifrar:** usá solo cuentas de prueba. Antes de publicar en internet son obligatorios el HTTPS, con `ENCOMUNIDAD_COOKIE_SEGURA=true`, y un límite de intentos de ingreso, que todavía no existe.

### Qué hacer ante una situación

Desde el inicio, o desde la ficha del punto de partida, se eligen la escuela y la situación. La web muestra los pasos con la página de la guía provincial, y a quién recurrir en cada uno.

- **No se guarda la consulta:** la escuela, la situación y las respuestas viven solo en la pantalla. Al salir o recargar se empieza de nuevo ([ADR 12](docs/adr/0012-la-situacion-consultada-no-deja-rastro.md)). La página anterior del historial del navegador sí puede decir qué escuela se estaba viendo.
- **Tres preguntas opcionales** (edad, gestión y EOE) quitan los pasos que no corresponden. Sin respuesta, cada paso dice de qué depende. No se evalúa la gravedad.
- **Cada organismo dice con qué certeza figura:** atiende la localidad, no está informado qué localidades atiende, corresponde como respaldo, o falta cargarlo. Si falta, se puede proponer desde ahí. La propuesta no menciona la situación ni la escuela.
- **Un borrador lo ven solo revisión y administración**, con un aviso fijo de que no está validado. Hoy el único recorrido, el de consumo problemático, es un borrador: sin una de esas cuentas, el acceso no aparece.

### Mantener los recorridos

Con rol de administración, «Mi cuenta» lleva a «Mantener recorridos»: todas las versiones de cada situación ([ADR 15](docs/adr/0015-los-recorridos-son-datos-versionados.md)).

- **Corregir:** se crea un borrador a partir de otra versión y se editan la fuente, los pasos y los cuidados. Los pasos se pueden mover, sumar y quitar, y cada uno lleva su página. Si dos personas editan el mismo borrador, la segunda en guardar recibe un aviso y no pisa a la otra.
- **Comparar** dos versiones dice qué pasos son nuevos, cuáles se quitaron, cambiaron o se movieron.
- **Publicar** muestra antes todo el contenido y qué cambia. Pide el cargo de quien lo validó, la fecha, y confirmar que no hay nombres ni datos de personas. La versión anterior queda retirada en el mismo momento.
- **Retirar** deja la situación sin recorrido público.
- **Lo publicado no se edita ni se borra.** Si tiene un error, se retira o se publica otra versión; el texto queda en la base, y lo ve solo administración.

El nombre de una situación y su aclaración no se cambian desde acá. Una situación nueva entra con un archivo.

### Qué falta relevar

Al final del listado, «Qué falta relevar» dice, para una localidad o para todo Pilar, cuántas fichas hay, cuántas no tienen coordenadas, cuántas ayudan en cada temática y qué funciones de la red faltan. No pide cuenta ni muestra contactos.

- **Un cero significa que falta cargar,** no que el servicio no exista. Una institución puede contar en varias temáticas.
- **Cada función está** «Cubierta», si alguien la cumple para esa localidad; con «Territorio sin informar», si alguien la cumple pero no se sabe dónde; o «Falta cargar». Si mientras tanto corresponde otra, como el Servicio Zonal, lo dice.
- **Las funciones distritales**, como la Jefatura, tienen un solo estado para todo el partido. Al lado de cada institución figura qué territorio informó: «Cubierta» no significa que atienda todo Pilar.

### Proponer un cambio

Con una cuenta se puede proponer una corrección o avisar que un contacto no funciona, desde la ficha, y proponer una institución que falta, debajo del listado. «Mi cuenta» lleva a «Mis propuestas», con el estado de cada una.

**Nada se publica al enviarlo:** queda pendiente hasta que alguien la revisa. Toda propuesta lleva una fuente: un documento o la confirmación de la institución. En un aviso, la fuente es el propio aviso.

- Una institución nueva no pide coordenadas: su ubicación queda pendiente.
- Corregir la dirección suma un dato con su fuente. No mueve el punto del mapa.
- «Proponer un cambio de función» dice qué función cumple la institución y para qué localidades, o que dejó de cumplirla. Sin localidades, la ficha muestra «Territorio sin informar»: no significa que atienda todo Pilar.
- Los formularios piden no escribir datos de estudiantes, de familias ni contactos personales. El servidor no los detecta: los cuida quien revisa ([ADR 14](docs/adr/0014-datos-personales-en-las-propuestas.md)).

### Revisar una propuesta

Con rol de revisión o administración, «Mi cuenta» lleva a «Revisar propuestas»: las más antiguas primero, con lo que dice la ficha al lado de lo que se propone.

![La bandeja, con tres propuestas ficticias: lo que dice la ficha y lo que se propone, cada uno con su fuente](docs/revision.png)

- **Aprobar** publica el cambio y lo suma al historial. Pide la vigencia: «confirmado» es solo para lo que se comprobó con la institución, y un documento no alcanza. Si hay un contacto, también pide confirmar que no es de una persona.
- **Pedir datos** se la devuelve a quien la envió, que la completa desde «Mis propuestas».
- **Rechazar** pide un motivo de una lista. Si es «contiene datos de una persona», se borra lo que decía.

El valor anterior no se pierde: un dato o una función quedan en la ficha como descartados, y un nombre, un tipo, una localidad o una gestión quedan en el historial. Corregir la localidad no cambia la dirección ni el punto del mapa.

La propuesta propia la aprueba otra persona, salvo que quien la envió represente a esa institución. Un alta, siempre otra persona.

El historial está en la ficha, solo para quienes revisan: tiene correos. Lo que vino en la carga inicial figura así, sin autor.

### Acuerdos entre instituciones

Con una cuenta, la ficha muestra con quién trabaja la institución, para qué y con qué cargo hablar. Un acuerdo **vale cuando lo aceptan las dos partes** ([ADR 17](docs/adr/0017-los-acuerdos-requieren-dos-conformidades.md)). No reemplaza un convenio firmado.

- **Cargarlo:** desde la ficha de una de las dos, con una cuenta que la representa, que con eso ya lo acepta, o con rol de revisión, que no acepta por nadie. A qué institución representa cada cuenta lo asigna administración.
- **Aceptarlo:** con una cuenta de la institución («Confirmado por la institución») o por una constancia que registra quien revisa, con cargo, medio y fecha («Confirmado por constancia»). Quien representa a una parte no registra la constancia de la otra. Si la institución recibe después una cuenta, puede ratificarla.
- **Cambiarlo o renovarlo** crea otra versión. La anterior vale hasta que las dos acepten la nueva. Cada parte cambia su contacto sin pedir conformidad.
- **Darlo de baja** lo decide una sola parte, y es final. Si una parte no tiene cuenta, quien revisa registra su rechazo, su cambio de contacto o su baja con una constancia.
- **Vence** al terminar el día elegido, y se avisa 60 días antes. Sin fecha, no vence.
- **Quién lo ve:** cualquier cuenta ve los que valieron alguna vez. Lo pendiente, lo rechazado, las versiones anteriores y el historial, solo las dos partes y quienes revisan. Sin cuenta no se ve nada.

Los formularios piden no escribir nombres, datos de estudiantes ni la situación que originó el acuerdo. Si igual pasa, quien revisa puede borrar los textos: también da de baja el acuerdo. Los [respaldos](#respaldar-y-restaurar) anteriores los conservan.

En un recorrido, el organismo con el que la escuela elegida tiene un acuerdo vigente lo dice. Los acuerdos no entran en «Mi red» ni en lo que se imprime o descarga.

### Cargar un directorio nuevo

La API nunca pisa una base con datos. Para usar otro archivo hay que borrar el volumen y levantar otra vez:

```sh
docker compose down --volumes
ENCOMUNIDAD_DIRECTORIO=./datos-reales/directorio.json docker compose up
```

**Se borra todo lo que hay en la base.** También las cuentas, las propuestas, lo que se publicó con ellas, los acuerdos y el historial: hacé antes un respaldo. Los identificadores de las instituciones se mantienen, así que los enlaces y «Mi red» siguen sirviendo, siempre que no haya cambiado el orden de las fichas en los datos del MVP.

### Respaldar y restaurar

El respaldo tiene los contactos del directorio, las propuestas, los acuerdos, el historial y las cuentas, con el hash de sus claves: guardalo como los datos reales. Git ignora los `.dump`. Uno viejo conserva lo que después se borró por tener datos de una persona, y restaurarlo lo trae de vuelta.

```sh
docker compose exec -T base pg_dump --username=encomunidad --format=custom encomunidad > respaldo.dump
```

Para restaurarlo, sobre una base nueva o sobre la que está en uso, que se reemplaza completa:

```sh
docker compose stop api
docker compose up --detach --wait base
docker compose exec -T base pg_restore --username=encomunidad --dbname=encomunidad --clean --if-exists --single-transaction < respaldo.dump
docker compose up
```

En Windows, estos comandos van en WSL: PowerShell altera los archivos binarios al redirigirlos.

### Desde el celular

Con el celular y la computadora en la misma red:

```sh
ENCOMUNIDAD_ESCUCHA=0.0.0.0 docker compose up
```

En el celular, abrí `http://<IP de la computadora>:8080`. En Windows la IP sale de `ipconfig` (no sirve la que muestra WSL) y el firewall puede pedir permiso. Mientras esté levantado, cualquiera en esa red puede entrar: usalo solo en redes de confianza.

### «Mi red»

Las instituciones que se agregan desde la ficha quedan en el `localStorage` de ese navegador: solo `id`, nombre, localidad y tipo, nunca contactos. No se envían a ningún servidor.

Al volver se comparan con el directorio. Si una exportación nueva cambió el `id`, se reconoce a la institución por los otros tres datos. Si no hay una sola coincidencia, la web lo dice y no la reemplaza por otra: también pasa si se corrigió su nombre, y hay que agregarla de nuevo.

Desde el panel, la selección se imprime o se descarga en Excel (`.xlsx`) con todos los datos de cada ficha. Si falta la respuesta de alguna, no se descarga nada incompleto. El archivo tiene una fila por dato y todas las celdas son texto: los teléfonos conservan el `+` y los ceros, y nada se ejecuta como fórmula. La librería que lo arma se descarga recién al tocar el botón; si falla, la web avisa y se puede reintentar. El archivo sí incluye contactos.

## Compilar y probar la API

Hace falta JDK 21 y Docker en marcha: las pruebas usan un PostgreSQL real, que se crea y se borra solo. Maven lo descarga el wrapper la primera vez.

```sh
cd api
./mvnw verify
```

En Windows, `.\mvnw.cmd verify`.

Las pruebas usan instituciones ficticias. El directorio real no está en este repositorio porque contiene datos de contacto de personas.

## Levantar la API

```sh
cd api
./mvnw spring-boot:test-run
```

Crea una base temporal en Docker, que se borra al terminar. Arranca en <http://localhost:8080> con instituciones ficticias. La documentación interactiva está en <http://localhost:8080/swagger-ui.html>.

| Ruta | Respuesta | Filtros opcionales |
| --- | --- | --- |
| `GET /api/v1/instituciones` | Listado ordenado por nombre | `q`, `localidad`, `tipo`, `necesidad`, `recursero`, `conPunto` |
| `GET /api/v1/instituciones/{id}` | Ficha completa: funciones con su territorio, contactos, horarios y demás datos, con su fuente, su fecha y su vigencia | |
| `GET /api/v1/instituciones/{id}/red` | Red cercana de una institución | `alcance` (`localidad` o `radio`), `tipo`, `necesidad`, `recursero` |
| `GET /api/v1/red` | Red de una localidad o de todo el partido | `localidad`, `tipo`, `necesidad`, `recursero` |
| `GET /api/v1/catalogos` | Valores posibles de los filtros y, en `funcionesAsignables`, todas las funciones que se pueden proponer | |
| `GET /api/v1/relevamiento` | Cuántas fichas hay por necesidad y qué funciones faltan, sin contactos | `localidad` |
| `GET /api/v1/localidades` | Perímetros en GeoJSON, `null` si no se cargaron | |

Las de recorridos:

| Ruta | Quién | Para qué |
| --- | --- | --- |
| `GET /api/v1/recorridos/situaciones` | Todos | Las que tienen un recorrido publicado. Quienes revisan ven también el último borrador |
| `POST /api/v1/recorridos/consulta` | Todos | Los pasos ante una situación, con los organismos que corresponden a la escuela |
| `GET /api/v1/recorridos/versiones` | Administración | Todas las versiones, en cualquier estado |
| `POST /api/v1/recorridos/versiones` | Administración | Crear un borrador a partir de otra versión |
| `GET` y `PUT /api/v1/recorridos/versiones/{id}` | Administración | Ver una versión entera y guardar un borrador |
| `GET /api/v1/recorridos/versiones/{id}/diferencias` | Administración | Qué cambió desde otra versión, que va en `con` |
| `POST /api/v1/recorridos/versiones/{id}/publicacion` y `/retiro` | Administración | Publicar, que retira la anterior, y retirar |

La consulta va en el cuerpo de un `POST` y no se guarda en ningún lado, tampoco en los registros ([ADR 12](docs/adr/0012-la-situacion-consultada-no-deja-rastro.md)). Una situación que no existe y un borrador que no se puede ver responden lo mismo: 404 `recorrido-inexistente`.

Las direcciones de mantenimiento llevan el id de la versión y nunca la situación. Guardar y publicar mandan la `edicion` que se vio, y publicar, también la versión que se reemplaza: si algo cambió mientras tanto responden 409, con `edicion-vencida` o `publicacion-vencida`.

Cada archivo de `api/src/main/resources/recorridos/` carga una situación con su primer borrador. Si la situación ya está en la base, no se vuelve a leer: se corrige desde la web ([ADR 15](docs/adr/0015-los-recorridos-son-datos-versionados.md)).

Las de cuentas:

| Ruta | Quién | Para qué |
| --- | --- | --- |
| `GET`, `POST` y `DELETE /api/v1/sesion` | Todos | Saber quién ingresó, ingresar y salir |
| `PUT /api/v1/sesion/clave` | Con cuenta | Cambiar la propia clave |
| `GET` y `POST /api/v1/usuarios` | Administración | Listar y crear cuentas |
| `PATCH /api/v1/usuarios/{id}` | Administración | Cambiar rol, institución o estado, o generar otra clave |

Las de propuestas:

| Ruta | Quién | Para qué |
| --- | --- | --- |
| `POST /api/v1/propuestas` | Con cuenta | Enviar un alta, una corrección, un aviso o un cambio de función |
| `GET /api/v1/propuestas/mias` | Con cuenta | Ver las propias y su estado |
| `GET /api/v1/propuestas/{id}` | Quien la envió y quienes revisan | Ver el detalle. Para los demás, 404 |
| `POST /api/v1/propuestas/{id}/respuesta` | Quien la envió | Completar los datos pedidos: vuelve a pendiente |
| `GET /api/v1/propuestas?estado=` | Revisión | Ver las que están en un estado, las más antiguas primero. Sin filtro, las pendientes |
| `POST /api/v1/propuestas/{id}/aprobacion` | Revisión | Aprobar y publicar |
| `POST /api/v1/propuestas/{id}/rechazo` | Revisión | Rechazar, con un motivo |
| `POST /api/v1/propuestas/{id}/pedido-de-datos` | Revisión | Pedir lo que falta |
| `GET /api/v1/instituciones/{id}/historial` | Revisión | Ver los cambios de una ficha |

Quien revisa manda la `version` que vio. Si algo no permite resolverla, no se cambia nada:

| Código | Cuándo |
| --- | --- |
| `propuesta-modificada` (409) | Otra persona ya la cambió |
| `dato-modificado` (409) | Lo que se corrige cambió en la ficha después de enviada |
| `transicion-invalida` (409) | Su estado no permite ese paso |
| `propuesta-propia` (403) | La envió quien la quiere aprobar |

Las de acuerdos piden una cuenta. Lo que puede cada una depende de a qué institución representa:

| Ruta | Quién | Para qué |
| --- | --- | --- |
| `GET /api/v1/instituciones/{id}/acuerdos` | Con cuenta | Ver los de una institución. Los pendientes y rechazados, solo las partes y quienes revisan |
| `POST /api/v1/acuerdos` | Una parte o revisión | Cargar uno |
| `POST /api/v1/acuerdos/{id}/versiones` | Una parte o revisión | Proponer un cambio o una renovación |
| `POST /api/v1/acuerdos/{id}/versiones/{version}/conformidad` | La parte, o revisión con constancia | Aceptar, o ratificar una constancia |
| `POST /api/v1/acuerdos/{id}/versiones/{version}/rechazo` | La parte, o revisión con constancia si no tiene cuenta | Rechazar una versión pendiente |
| `PUT /api/v1/acuerdos/{id}/partes/{institucion}` | Ídem | Cambiar su contacto |
| `POST /api/v1/acuerdos/{id}/baja` | Ídem | Darlo de baja |
| `POST /api/v1/acuerdos/{id}/borrado` | Revisión | Borrar los textos |
| `GET /api/v1/acuerdos/{id}/historial` | Las partes y revisión | Ver qué pasó. Los correos, solo quienes revisan |

Un acuerdo que no se puede ver responde 404 `acuerdo-inexistente`; uno que se ve pero no se puede cambiar, 403 `sin-permiso`. Si ya no admite el cambio, 409: `version-resuelta`, `version-vencida`, `version-abierta`, `conformidad-repetida` o `acuerdo-de-baja`.

Una ruta que no está en la lista de `Seguridad` se rechaza: 401 `sin-sesion` o 403 `sin-permiso`. Los pedidos que modifican algo repiten en la cabecera `X-XSRF-TOKEN` el valor de la cookie `XSRF-TOKEN`, que entrega `GET /api/v1/sesion`. Las decisiones están en el [ADR 5](docs/adr/0005-sesion-en-el-servidor.md).

Para tener una cuenta mientras desarrollás, pasá las mismas dos variables a `./mvnw spring-boot:test-run`. En Safari hace falta además `ENCOMUNIDAD_COOKIE_SEGURA=false`.

Solo la ficha incluye contactos, y son los institucionales: el listado, la red y la búsqueda por texto no los tienen en cuenta. Si dos fuentes informan distinto la dirección o el horario, la ficha trae los dos valores y lo avisa en `fuentesDifieren`. Los errores siguen el RFC 9457 y traen un `codigo` estable: `parametro-invalido` (400), `institucion-inexistente` (404), `sede-sin-coordenadas` (422) o `directorio-no-disponible` (503), si la base no responde.

Los registros no muestran datos: de cada excepción quedan el tipo, el SQLSTATE y la traza, sin el mensaje. Para verlo mientras desarrollás, con datos ficticios, agregá `LOGGING_EXCEPTIONCONVERSIONWORD=%wEx`.

### Usar un directorio propio

Con Node.js, desde la raíz y con `data.js` guardado en `datos-reales/` (Git lo ignora):

```sh
node herramientas/exportar-directorio.cjs datos-reales/data.js datos-reales/directorio.json --pendientes datos-reales/pendientes.json
cd api
ENCOMUNIDAD_DIRECTORIO_RUTA=../datos-reales/directorio.json ./mvnw spring-boot:test-run
```

El exportador copia una lista explícita de campos y se detiene ante uno que no conoce. En pantalla informa solo cantidades. Si un dato no es válido, la API no arranca y dice qué institución y qué campo corregir, sin mostrar el valor. También pasa si un mismo servicio esencial está escrito de dos formas: hay que unificarlo. Un archivo generado con una versión anterior hay que volver a exportarlo.

#### Revisar los contactos

Solo se publican los contactos que se reconocen como institucionales. Los que pueden ser de una persona, y los textos que pueden nombrarla, quedan afuera y se guardan en `pendientes.json` ([ADR 11](docs/adr/0011-publicar-solo-contactos-institucionales.md)).

Para resolverlos, copiá los que quieras a `datos-reales/decisiones.json`, completá `decision` y volvé a exportar con `--decisiones datos-reales/decisiones.json`:

| Campo | Valores |
| --- | --- |
| `decision` | `publicar`, `excluir` o `fragmento`. En `null` sigue pendiente |
| `fragmento` | La parte que se puede publicar, copiada tal cual del valor |
| `institucion` | Opcional: limita la decisión a la institución con ese nombre |
| `vigencia` | Opcional: `{"estado": "CONFIRMADO", "desde": "2026-12-01"}`. El estado puede ser también `POR_CONFIRMAR` o `DESCARTADO`, y `desde` puede faltar |

Para adelantar los teléfonos y correos más claros, `node herramientas/decidir-contactos.mjs datos-reales/decisiones.json` simula las decisiones e informa cantidades; con `--escribir` las guarda y deja una copia `.bak`. Los textos, las direcciones y los casos dudosos quedan siempre en `null`. No cambia lo ya decidido.

`herramientas/decisiones-ficticias.json` tiene un ejemplo de cada caso. Si una decisión ya no coincide con ningún dato, el exportador se detiene e indica su número.

Los datos salen «por confirmar» salvo que una decisión diga otra cosa: el MVP no registra si alguien los comprobó con la institución.

La demostración se regenera así:

```sh
node herramientas/exportar-directorio.cjs herramientas/datos-ficticios.json api/src/main/resources/directorio-demo.json --decisiones herramientas/decisiones-ficticias.json
node --test 'herramientas/pruebas/*.test.cjs'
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

Las pruebas en navegador usan la aplicación empaquetada. Con el jar y el build ya compilados, desde la raíz:

```sh
docker build -t ghcr.io/sanchezsan2809/en-comunidad-api:latest api
docker build -t ghcr.io/sanchezsan2809/en-comunidad-web:latest web
docker compose pull base
export ENCOMUNIDAD_ADMIN_CORREO=admin@example.com ENCOMUNIDAD_ADMIN_CLAVE=clave-de-prueba
docker compose up --detach --wait --pull never
cd web
npx playwright install --only-shell chromium
npm run e2e
```

Sin las dos variables, las pruebas con cuenta se saltean. Si la base ya tenía cuentas, tienen que ser las de esa base.

Los tipos de la API se generan desde su contrato. Si cambia la API:

```sh
cd api && ./mvnw verify
cd ../web && npm run api:tipos
```

## Flujo de trabajo

1. Cada cambio se hace en una rama y se propone con un PR a `master`.
2. GitHub Actions ejecuta el job `verificar`: comprueba que no haya archivos de datos reales versionados, prueba los exportadores y corre `./mvnw verify`.
3. El job `verificar-web` comprueba que los tipos estén al día con la API y corre lint, tipos, pruebas y compilación de la web.
4. El job `imagen` construye las dos imágenes Docker con el jar y el build que se acaban de probar, levanta `compose.yml` y recorre la aplicación en un navegador, en tamaño computadora y celular.
5. Con todo en verde, se hace el merge. `master` se vuelve a verificar y el job `publicar` publica esas mismas imágenes, con las etiquetas `latest` y `sha-<commit corto>`.

Dependabot propone cada semana las actualizaciones de Maven, de npm y de las acciones. Las menores llegan agrupadas; las mayores, en un PR aparte.

## Cómo está organizado

| Carpeta | Contenido |
| --- | --- |
| `api/` | Dominio en Java puro y API REST con Spring Boot |
| `web/` | Web en React y TypeScript |
| `docs/adr/` | Decisiones de arquitectura aceptadas |
| `herramientas/` | Datos ficticios, exportadores del directorio y de los casos de paridad, y sus pruebas |
| `mvp/` | Código y diseño (`mvp/diseno/`) de la versión original, que se usan como referencia |

Dentro de `api/`, las dependencias van en un solo sentido: `web` usa a los demás, `propuestas` usa `auditoria`, `cuentas`, `directorio` y `red`, `auditoria` usa `cuentas` y `directorio`, `acuerdos` usa `auditoria`, `cuentas` y `directorio`, `recorridos` usa `auditoria`, `cuentas`, `directorio` y `red`, y `directorio` usa `red`. `ArquitecturaTest` lo comprueba.

| Paquete | Responsabilidad |
| --- | --- |
| `ar.encomunidad.red` | Dominio, sin dependencias externas |
| `ar.encomunidad.directorio` | Fichas, sedes, coberturas, datos con su fuente y vigencia, interfaz `Directorio` y búsqueda por texto |
| `ar.encomunidad.directorio.archivo` | Lee y valida el directorio desde un JSON |
| `ar.encomunidad.directorio.postgres` | Directorio en PostgreSQL y carga inicial. El esquema está en `resources/db/migration` |
| `ar.encomunidad.cuentas` | Cuentas, roles y reglas de las claves |
| `ar.encomunidad.cuentas.postgres` | Cuentas en PostgreSQL y primera cuenta |
| `ar.encomunidad.propuestas` | Propuestas, sus contenidos y las reglas para enviarlas, responderlas y revisarlas |
| `ar.encomunidad.propuestas.postgres` | Propuestas en PostgreSQL |
| `ar.encomunidad.acuerdos` | Acuerdos, sus versiones, la conformidad de cada parte y quién puede qué |
| `ar.encomunidad.acuerdos.postgres` | Acuerdos en PostgreSQL |
| `ar.encomunidad.auditoria` | Historial de lo que se publicó, de los acuerdos y de los recorridos. Solo suma: no se edita ni se borra |
| `ar.encomunidad.auditoria.postgres` | Historial en PostgreSQL |
| `ar.encomunidad.recorridos` | Situaciones, pasos con sus condiciones, qué organismo corresponde a cada escuela, y las versiones con sus diferencias |
| `ar.encomunidad.recorridos.postgres` | Recorridos en PostgreSQL y carga del primer borrador |
| `ar.encomunidad.registro` | Escribe las excepciones sin su mensaje |
| `ar.encomunidad.web` | Controladores, DTO, errores, sesión y permisos |

## Diseño del dominio

- **Alcance** (Strategy): `MismaLocalidad`, `RadioEnKm` y `TodoElPartido` deciden qué entra en la consulta.
- **Filtros** (Specification): tipo, necesidad y recursero se combinan con `and`, `or` y `negate`.
- **ConsultaDeRed** arma el resultado. La red esencial se devuelve siempre, sin importar alcance ni filtros, y una institución aparece una sola vez aunque cumpla varias funciones.
- **RevisionDePropuestas** es la única que cambia el directorio. Aprobar cambia el estado, publica y registra en una sola transacción; el dominio la pide con la interfaz `Transaccion`, sin conocer Spring.
- **Relevamiento** cuenta lo cargado y dice qué funciones faltan. Busca con **QuienesCumplen**, la misma clase que usan los recorridos: así no pueden contradecirse.
- **ConsultaDeRecorrido** combina un recorrido, igual para todas las escuelas, con lo que el directorio dice de una localidad. No guarda nada: el resultado existe solo en la respuesta.
- **EdicionDeRecorridos** mantiene las versiones. Publicar retira la anterior y registra quién lo hizo en una sola transacción. Está separada de la consulta: **Recorridos**, lo que usa la consulta, no sabe pedir una versión ni escribir.
- **GestionDeAcuerdos** decide quién puede hacer qué, y **Acuerdo**, qué cambios son válidos. Cada cambio devuelve otro acuerdo, y se guarda junto con su registro en una sola transacción.
- **Necesidad** (enum), **Localidad**, **TipoInstitucion**, **Funcion** y **Coordenada** (value objects) reemplazan los textos sueltos.

El diagrama de clases está en [`docs/diagramas/dominio.puml`](docs/diagramas/dominio.puml), y lo que falta construir, en [`docs/diagramas/articulacion.puml`](docs/diagramas/articulacion.puml).

### Glosario

- **Efector:** institución que aparece en el resultado de una consulta, con su distancia al origen cuando se puede medir.
- **Recursero:** guía de recursos que agrupa instituciones y les asigna las localidades que atienden, aunque su sede esté en otra.
- **Función:** lo que una institución cumple en la red, por ejemplo Niñez. No es su tipo, y puede cumplir varias.
- **Función distrital:** la que se cumple para todo el partido y no localidad por localidad. Lo es la función, no la institución.
- **Red esencial:** quienes cumplen una función marcada como siempre visible. Una sede es principal si es la primera en al menos una de esas funciones: la más cercana, cuando se puede medir.
- **Atención:** una institución en una sede. La principal la ubica en la consulta. Una sede puede alojar a varias instituciones.
- **Cobertura:** qué función se cumple en una atención y para qué localidades. Sin localidades, el territorio no está informado: no significa «todo Pilar».
- **Respaldo:** la función a la que se recurre donde nadie cumple otra. El de Servicio Local es Servicio Zonal.
- **Recorrido:** los pasos ante una situación, según una guía. Tiene versiones: borrador, publicada o retirada.
- **Edición:** cuántas veces se guardó un borrador. Sirve para no pisar lo que guardó otra persona.
- **Situación:** lo que motiva la consulta, por ejemplo un consumo problemático. Nunca un caso ni una persona.
- **Contexto:** las respuestas sobre edad, gestión y EOE. Lo que no se contesta no descarta ningún paso.
- **Organismo:** quien cumple la función que pide un paso, con la cobertura que lo respalda.
- **Acuerdo:** dos instituciones que trabajan juntas para algo. No es un convenio, y no dice qué caso lo originó.
- **Parte:** una de las dos instituciones de un acuerdo, con su cargo y su vía de contacto.
- **Conformidad:** la aceptación de una versión por una parte, con su cuenta o por constancia.
- **Constancia:** lo que una parte decidió fuera de la aplicación, registrado por quien revisa. Ratificarla es confirmarla después con una cuenta de la institución.
- **Alcance:** hasta dónde llega una consulta: la localidad, un radio en kilómetros o todo el partido.

### Reglas y pruebas

| RF | Regla | Test |
| --- | --- | --- |
| RF-03 | El alcance inicial es toda la localidad, sin imponer un radio. | `ConsultaDeRedTest.localidadCompleta` |
| RF-04 | Se puede ampliar a 5 km en línea recta. Las sedes sin coordenadas quedan afuera y nunca se inventa una distancia. | `ConsultaDeRedTest.radio`, `ConsultaDeRedTest.sinDistanciaInventada` |
| RF-07 | La red esencial se ve siempre, aunque exceda el alcance y los filtros. | `ConsultaDeRedTest.redEsencial`, `ConsultaDeRedTest.redEsencialSoloConRecursero`, `ConsultaDeRedTest.variasFunciones`, `ConsultaDeRedTest.funcionNoVisible` |
| RF-12 | La consulta por recursero suma las sedes externas que ese recursero asigna a la localidad de origen, sin cambiar su localidad real. | `ConsultaDeRedTest.sedeExterna` |
| RF-13 | Cada dato conserva su fuente. Si dos fuentes informan distinto la dirección o el horario, se conservan las dos y la ficha lo avisa. | `FichaTest.fuentesQueDifieren` |
| RF-17 | Un cambio al directorio entra como propuesta, con su fuente, y se publica recién al aprobarse. | `PropuestasTest`, `RevisionTest.aprobarCorreccion`, `ArquitecturaTest.SOLO_LA_REVISION_EDITA_EL_DIRECTORIO` |
| RF-19 | Se cuentan las fichas por localidad y necesidad, también las que dan cero. Da lo mismo que el MVP. | `RelevamientoTest.conteos`, `ApiDeLecturaTest.conteos` |
| RF-22 | Quienes revisan ven en una bandeja todas las propuestas, las más antiguas primero, con lo que dice la ficha. | `RevisionTest.bandeja` |
| RF-23 | Una propuesta se aprueba, se rechaza con un motivo o vuelve a quien la envió. No hay otros pasos, y la propia la aprueba otra persona, salvo que quien la envió represente a la institución. | `PropuestaTest.transiciones`, `PropuestaTest.prohibidas`, `RevisionTest.propia` |
| RF-24 | Aprobar cambia el estado, publica y registra, o no hace nada. | `RevisionTest.todoONada`, `RevisionTest.simultaneas`, `RevisionTest.datoModificado` |
| RF-25 | Cada cambio guarda fecha, autor, revisor y su rol, fuente, valor anterior y valor nuevo. No se edita ni se borra. | `RevisionTest.aprobarCorreccion`, `EsquemaTest.historialIntacto` |
| RF-26 | El servidor decide qué puede cada rol, también si se llama a la API sin la web. | `PermisosTest` |
| RF-28 | Cada dato tiene una vigencia: confirmado, por confirmar o descartado. | `DirectorioEnArchivoTest.datosConFuente` |
| RF-30 | Cada función que cumple una institución dice para qué localidades, o que no está informado. Se cambia con una propuesta. | `RevisionTest.cambiosDeCobertura`, `RevisionTest.coberturaModificada`, `FichaTest.funcionesDeLasCoberturas` |
| RF-31 | Ante una situación se ven los pasos, cada uno con su página de la guía. | `RecorridoTest.invalidos`, `RecorridosTest.pasosSegunElContexto`, `recorrido.test.tsx` |
| RF-32 | Los pasos se adaptan a la edad, la gestión y si hay EOE. Uno se oculta solo si una respuesta lo contradice. | `RecorridoTest.condiciones`, `ConsultaDeRecorridoTest.pasos` |
| RF-33 | Cada paso lleva a quien cumple la función para la localidad de la escuela, o avisa que falta cargarlo. | `ConsultaDeRecorridoTest.enLaLocalidad`, `ConsultaDeRecorridoTest.sinTerritorio`, `ConsultaDeRecorridoTest.porRespaldo`, `ConsultaDeRecorridoTest.faltaCargar` |
| RF-34 | Se ve qué tener a mano, sin campos para completar. | `recorrido.test.tsx` |
| RF-35 | Se registran acuerdos entre dos instituciones. Valen con la conformidad de ambas, y se ven en sus fichas y en los recorridos. | `AcuerdoTest`, `AcuerdosTest`, `MigracionDeAcuerdosTest.reglas`, `acuerdos.test.tsx`, `acuerdos.e2e.ts` |
| RF-36 | Se puede avisar que un dato no funciona. Al aprobarse, queda descartado. | `RevisionTest.aprobarAviso` |
| RF-37 | Se ve qué funciones faltan en cada localidad. Un territorio sin informar no cuenta como cubierto. | `RelevamientoTest.cubierta`, `RelevamientoTest.sinCargar`, `RelevamientoTest.distrital`, `ApiDeLecturaTest.funcionesSinCubrir`, `relevamiento.test.tsx`, `relevamiento.e2e.ts` |
| RF-38 | Los recorridos tienen versiones. Un borrador no se presenta como válido, y se publica con quien lo validó. | `RecorridoTest.transiciones`, `ConsultaDeRecorridoTest.visibilidad`, `RecorridosTest.borradorOculto`, `EdicionDeRecorridosTest`, `DiferenciasTest`, `mantenimiento.test.tsx`, `mantener.e2e.ts` |

Que la consulta de un recorrido no deja rastro lo comprueban `RecorridosTest.sinRastro`, en los registros, y `recorrido.test.tsx` y `recorrido.e2e.ts`, en el navegador.

`ParidadConMvpTest` comprueba RF-03, RF-04, RF-07 y RF-12 contra las respuestas del MVP, y `ParidadPorHttpTest` repite los casos a través de la API.

### Enum y value objects, no entidades

`Necesidad` es un enum porque el conjunto es cerrado y conocido: son las ocho del MVP, y el compilador impide usar una que no exista. `Localidad`, `TipoInstitucion` y `Funcion` no tienen identidad ni ciclo de vida propios: dos con los mismos valores son la misma, así que son value objects inmutables que se comparan por valor. Pasarían a ser entidades solo si tuvieran datos propios que cambien con el tiempo, y hoy no los tienen.

`Fuente`, `Vigencia` y `Fecha` también son value objects. `Dato`, `Sede`, `Atencion` y `Cobertura` son entidades: tienen un UUID, porque una propuesta tiene que poder señalar un dato aunque haya otro con el mismo valor.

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
