-- Lo que se propone cambiar. Nada de esto se publica hasta que alguien lo revise.

-- Para comprobar que el dato señalado sea de la institución señalada.
ALTER TABLE dato ADD CONSTRAINT dato_de_su_institucion UNIQUE (id, institucion);

CREATE TABLE propuesta (
    id            uuid PRIMARY KEY,
    autor         uuid NOT NULL REFERENCES usuario,
    creada        timestamptz NOT NULL,
    estado        text NOT NULL CHECK (estado IN ('PENDIENTE', 'CON_DATOS_PEDIDOS', 'APROBADA', 'RECHAZADA')),
    -- Sube con cada cambio: dos personas no pueden modificar lo mismo sin enterarse.
    version       bigint NOT NULL,
    clase         text NOT NULL CHECK (clase IN ('ALTA', 'DATO', 'ATRIBUTO', 'AVISO')),
    -- Vacía en un alta: todavía no hay institución.
    institucion   uuid REFERENCES institucion CHECK ((institucion IS NULL) = (clase = 'ALTA')),
    campo         text CHECK (campo IN ('TELEFONO', 'CORREO', 'INSTAGRAM', 'CONTACTO', 'HORARIO', 'DIRECCION',
        'ACLARACION_DE_SEDE', 'POBLACION', 'ACTIVIDADES')),
    atributo      text CHECK (atributo IN ('NOMBRE', 'TIPO', 'LOCALIDAD', 'GESTION')),
    -- El que se reemplaza o el que no funciona.
    dato          uuid,
    valor         text CHECK (btrim(valor) <> ''),
    -- Lo que decía el atributo al enviarla. Si después cambió, quien revisa tiene que saberlo.
    valor_visto   text,
    nombre        text CHECK (btrim(nombre) <> ''),
    localidad     text REFERENCES localidad ON UPDATE CASCADE,
    tipo          text REFERENCES tipo ON UPDATE CASCADE,
    direccion     text CHECK (btrim(direccion) <> ''),
    -- No va a la tabla «fuente» hasta aprobarse: puede tener un dato personal (ADR 14).
    fuente_nombre text NOT NULL CHECK (btrim(fuente_nombre) <> ''),
    fuente_enlace text CHECK (fuente_enlace ~* '^https?://'),
    fuente_fecha  text CHECK (fuente_fecha ~ '^[12][0-9]{3}(-[0-9]{2}-[0-9]{2})?$'),
    pedido        text CHECK (btrim(pedido) <> ''),
    respuesta     text CHECK (btrim(respuesta) <> ''),
    FOREIGN KEY (dato, institucion) REFERENCES dato (id, institucion),
    CHECK (estado <> 'CON_DATOS_PEDIDOS' OR pedido IS NOT NULL),
    -- Cada clase usa solo sus columnas.
    CHECK ((campo IS NOT NULL) = (clase = 'DATO')),
    CHECK ((atributo IS NOT NULL) = (clase = 'ATRIBUTO')),
    CHECK (dato IS NULL OR clase IN ('DATO', 'AVISO')),
    CHECK (clase <> 'AVISO' OR dato IS NOT NULL),
    CHECK (valor IS NULL OR clase IN ('DATO', 'ATRIBUTO')),
    CHECK (valor_visto IS NULL OR clase = 'ATRIBUTO'),
    CHECK (clase = 'ALTA' OR num_nonnulls(nombre, localidad, tipo, direccion) = 0),
    -- Y las tiene completas. Al rechazarla se puede borrar lo propuesto, si nombra a una persona.
    CHECK (estado = 'RECHAZADA' OR clase NOT IN ('DATO', 'ATRIBUTO') OR valor IS NOT NULL),
    CHECK (estado = 'RECHAZADA' OR clase <> 'ALTA' OR num_nulls(nombre, localidad, tipo) = 0)
);

CREATE INDEX propuesta_por_autor ON propuesta (autor, creada);

CREATE UNIQUE INDEX un_aviso_abierto ON propuesta (autor, dato)
    WHERE clase = 'AVISO' AND estado IN ('PENDIENTE', 'CON_DATOS_PEDIDOS');

-- Los datos de un alta. Uno por campo.
CREATE TABLE propuesta_dato (
    propuesta uuid REFERENCES propuesta,
    campo     text CHECK (campo IN ('TELEFONO', 'CORREO', 'INSTAGRAM', 'CONTACTO', 'HORARIO', 'ACLARACION_DE_SEDE',
        'POBLACION', 'ACTIVIDADES')),
    valor     text NOT NULL CHECK (btrim(valor) <> ''),
    PRIMARY KEY (propuesta, campo)
);
