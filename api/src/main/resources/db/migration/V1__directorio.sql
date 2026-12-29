-- Directorio de instituciones. Propuestas, cuentas e historial llegan en sus propias migraciones.
-- Los catálogos usan su nombre o su código como clave. Lo que se puede señalar o enlazar, un UUID (ADR 7).
-- Las fechas son texto: «2024» es un año, y guardarlo como día sería inventar el resto.

CREATE TABLE localidad (
    nombre    text PRIMARY KEY CHECK (btrim(nombre) <> ''),
    -- Coordenadas de un MultiPolygon de GeoJSON. Solo se dibujan: por eso no hace falta PostGIS (ADR 4).
    perimetro text CHECK (perimetro IS JSON ARRAY)
);

CREATE TABLE tipo (
    nombre text PRIMARY KEY CHECK (btrim(nombre) <> '')
);

CREATE TABLE recursero (
    clave  text PRIMARY KEY CHECK (btrim(clave) <> ''),
    nombre text NOT NULL CHECK (btrim(nombre) <> ''),
    anio   integer,
    orden  integer NOT NULL UNIQUE
);

CREATE TABLE funcion (
    codigo          text PRIMARY KEY CHECK (codigo ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    nombre          text NOT NULL UNIQUE CHECK (btrim(nombre) <> ''),
    siempre_visible boolean NOT NULL
);

CREATE TABLE fuente (
    id     uuid PRIMARY KEY,
    nombre text NOT NULL CHECK (btrim(nombre) <> ''),
    enlace text CHECK (enlace ~* '^https?://'),
    fecha  text CHECK (fecha ~ '^[12][0-9]{3}(-[0-9]{2}-[0-9]{2})?$'),
    -- Sin NULLS NOT DISTINCT, dos fuentes iguales sin enlace ni fecha no se considerarían repetidas.
    UNIQUE NULLS NOT DISTINCT (nombre, enlace, fecha)
);

CREATE TABLE institucion (
    id         uuid PRIMARY KEY,
    -- Número de la ficha en el MVP. Vacío en las que se agreguen después. No se publica.
    numero_mvp text UNIQUE,
    nombre     text NOT NULL CHECK (btrim(nombre) <> ''),
    tipo       text NOT NULL REFERENCES tipo ON UPDATE CASCADE,
    gestion    text CHECK (gestion IN ('ESTATAL', 'COMUNITARIA', 'PRIVADA')),
    revisada   text CHECK (revisada ~ '^[12][0-9]{3}(-[0-9]{2}-[0-9]{2})?$')
);

CREATE TABLE institucion_alias (
    institucion uuid REFERENCES institucion,
    orden       integer,
    alias       text NOT NULL,
    PRIMARY KEY (institucion, orden)
);

CREATE TABLE institucion_necesidad (
    institucion uuid REFERENCES institucion,
    necesidad   text CHECK (necesidad IN ('CONTINUIDAD_EDUCATIVA', 'ALIMENTACION_Y_APOYO_MATERIAL', 'SALUD',
        'PROTECCION_Y_ACCESO_A_DERECHOS', 'CULTURA_Y_LECTURA', 'DEPORTE_Y_RECREACION',
        'PARTICIPACION_Y_ACOMPANAMIENTO_COMUNITARIO', 'RESPUESTA_A_EMERGENCIAS')),
    PRIMARY KEY (institucion, necesidad)
);

CREATE TABLE institucion_fuente (
    institucion uuid REFERENCES institucion,
    orden       integer,
    fuente      uuid NOT NULL REFERENCES fuente,
    PRIMARY KEY (institucion, orden)
);

-- Van en dos tablas porque una institución puede figurar en un recursero sin localidades asignadas.
CREATE TABLE institucion_recursero (
    institucion uuid REFERENCES institucion,
    recursero   text REFERENCES recursero ON UPDATE CASCADE,
    PRIMARY KEY (institucion, recursero)
);

CREATE TABLE institucion_recursero_localidad (
    institucion uuid,
    recursero   text,
    localidad   text REFERENCES localidad ON UPDATE CASCADE,
    PRIMARY KEY (institucion, recursero, localidad),
    FOREIGN KEY (institucion, recursero) REFERENCES institucion_recursero ON UPDATE CASCADE
);

CREATE TABLE sede (
    id        uuid PRIMARY KEY,
    localidad text NOT NULL REFERENCES localidad ON UPDATE CASCADE,
    direccion text CHECK (btrim(direccion) <> ''),
    latitud   double precision CHECK (latitud BETWEEN -90 AND 90),
    longitud  double precision CHECK (longitud BETWEEN -180 AND 180),
    precision_del_punto text CHECK (precision_del_punto IN ('MUNICIPAL', 'FUENTE', 'REFERENCIA')),
    CHECK ((latitud IS NULL) = (longitud IS NULL)),
    CHECK (precision_del_punto IS NULL OR latitud IS NOT NULL)
);

CREATE TABLE atencion (
    id          uuid PRIMARY KEY,
    institucion uuid NOT NULL REFERENCES institucion,
    sede        uuid NOT NULL REFERENCES sede,
    principal   boolean NOT NULL,
    UNIQUE (institucion, sede)
);

CREATE UNIQUE INDEX una_atencion_principal ON atencion (institucion) WHERE principal;

CREATE TABLE dato (
    id              uuid PRIMARY KEY,
    -- Conserva el orden en que se informaron.
    orden           bigint GENERATED ALWAYS AS IDENTITY,
    institucion     uuid NOT NULL REFERENCES institucion,
    campo           text NOT NULL CHECK (campo IN ('TELEFONO', 'CORREO', 'INSTAGRAM', 'CONTACTO', 'HORARIO',
        'DIRECCION', 'DIRECCION_ANTERIOR', 'ACLARACION_DE_SEDE', 'FUNCION', 'POBLACION', 'ACTIVIDADES',
        'OBSERVACIONES', 'REVISION')),
    valor           text NOT NULL CHECK (btrim(valor) <> ''),
    fuente          uuid REFERENCES fuente,
    vigencia        text NOT NULL CHECK (vigencia IN ('CONFIRMADO', 'POR_CONFIRMAR', 'DESCARTADO')),
    vigencia_desde  text CHECK (vigencia_desde ~ '^[12][0-9]{3}(-[0-9]{2}-[0-9]{2})?$'),
    aclaracion      text
);

CREATE INDEX dato_por_institucion ON dato (institucion);

CREATE TABLE cobertura (
    id             uuid PRIMARY KEY,
    atencion       uuid NOT NULL REFERENCES atencion,
    funcion        text NOT NULL REFERENCES funcion ON UPDATE CASCADE,
    fuente         uuid REFERENCES fuente,
    vigencia       text NOT NULL CHECK (vigencia IN ('CONFIRMADO', 'POR_CONFIRMAR', 'DESCARTADO')),
    vigencia_desde text CHECK (vigencia_desde ~ '^[12][0-9]{3}(-[0-9]{2}-[0-9]{2})?$'),
    UNIQUE (atencion, funcion)
);

-- Sin filas, el territorio no está informado. No significa «todo Pilar».
CREATE TABLE cobertura_localidad (
    cobertura uuid REFERENCES cobertura,
    localidad text REFERENCES localidad ON UPDATE CASCADE,
    PRIMARY KEY (cobertura, localidad)
);
