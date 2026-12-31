-- Dos instituciones que trabajan juntas (RF-35). Vale lo que aceptaron las dos (ADR 17).
-- Los textos quedan vacíos solo si se borraron por tener datos de una persona (ADR 14).

CREATE TABLE acuerdo (
    id      uuid PRIMARY KEY,
    creado  timestamptz NOT NULL,
    baja    timestamptz,
    borrado boolean NOT NULL DEFAULT false,
    CHECK (NOT borrado OR baja IS NOT NULL)
);

CREATE TABLE acuerdo_parte (
    acuerdo     uuid NOT NULL REFERENCES acuerdo,
    -- Dos lugares, y la clave impide que los ocupe la misma.
    lugar       smallint NOT NULL CHECK (lugar IN (1, 2)),
    institucion uuid NOT NULL REFERENCES institucion,
    cargo       text CHECK (btrim(cargo) <> ''),
    via         text CHECK (btrim(via) <> ''),
    borrado     boolean NOT NULL DEFAULT false,
    PRIMARY KEY (acuerdo, institucion),
    UNIQUE (acuerdo, lugar),
    CHECK (num_nulls(cargo, via) = CASE WHEN borrado THEN 2 ELSE 0 END)
);

CREATE INDEX acuerdo_por_institucion ON acuerdo_parte (institucion);

CREATE TABLE acuerdo_version (
    acuerdo     uuid NOT NULL REFERENCES acuerdo,
    numero      integer NOT NULL CHECK (numero > 0),
    proposito   text CHECK (btrim(proposito) <> ''),
    vencimiento date,
    -- «Vencida» no está: depende del día en que se mira.
    estado      text NOT NULL CHECK (estado IN ('PENDIENTE', 'VIGENTE', 'RECHAZADA', 'REEMPLAZADA')),
    creada_por  uuid NOT NULL REFERENCES usuario,
    creada      timestamptz NOT NULL,
    borrado     boolean NOT NULL DEFAULT false,
    PRIMARY KEY (acuerdo, numero),
    CHECK ((proposito IS NULL) = borrado)
);

CREATE UNIQUE INDEX una_version_pendiente ON acuerdo_version (acuerdo) WHERE estado = 'PENDIENTE';
CREATE UNIQUE INDEX una_version_vigente ON acuerdo_version (acuerdo) WHERE estado = 'VIGENTE';

-- Lo que una parte decidió fuera de la aplicación: aceptar, rechazar, cambiar su contacto o dar de baja.
CREATE TABLE acuerdo_constancia (
    id      uuid PRIMARY KEY,
    acuerdo uuid NOT NULL REFERENCES acuerdo,
    -- Un cargo, nunca un nombre.
    cargo   text CHECK (btrim(cargo) <> ''),
    medio   text NOT NULL CHECK (medio IN ('NOTA', 'CORREO', 'REUNION')),
    fecha   date NOT NULL,
    borrado boolean NOT NULL DEFAULT false,
    UNIQUE (id, acuerdo),
    CHECK ((cargo IS NULL) = borrado)
);

CREATE INDEX constancia_por_acuerdo ON acuerdo_constancia (acuerdo);

CREATE TABLE acuerdo_conformidad (
    acuerdo        uuid NOT NULL,
    version        integer NOT NULL,
    institucion    uuid NOT NULL,
    -- Vacía si la dio una cuenta de la institución.
    constancia     uuid UNIQUE,
    registrada_por uuid NOT NULL REFERENCES usuario,
    registrada     timestamptz NOT NULL,
    ratificada_por uuid REFERENCES usuario,
    ratificada     timestamptz,
    -- Una sola por institución y versión.
    PRIMARY KEY (acuerdo, version, institucion),
    FOREIGN KEY (acuerdo, version) REFERENCES acuerdo_version,
    FOREIGN KEY (acuerdo, institucion) REFERENCES acuerdo_parte,
    FOREIGN KEY (constancia, acuerdo) REFERENCES acuerdo_constancia (id, acuerdo),
    CHECK (num_nulls(ratificada_por, ratificada) IN (0, 2)),
    CHECK (ratificada IS NULL OR constancia IS NOT NULL)
);

-- Sin copiar ningún texto: esta tabla no se puede borrar y los textos sí.
CREATE TABLE cambio_de_acuerdo (
    id          uuid PRIMARY KEY,
    acuerdo     uuid NOT NULL REFERENCES acuerdo,
    que         text NOT NULL CHECK (que IN ('CARGA', 'VERSION', 'CONFORMIDAD', 'RATIFICACION', 'RECHAZO', 'CONTACTO',
        'BAJA', 'BORRADO')),
    version     integer,
    institucion uuid,
    constancia  uuid,
    usuario     uuid NOT NULL REFERENCES usuario,
    -- El que tenía al hacerlo: después puede cambiar.
    rol         text NOT NULL CHECK (rol IN ('CONSULTA', 'REVISION', 'ADMINISTRACION')),
    fecha       timestamptz NOT NULL,
    orden       bigint GENERATED ALWAYS AS IDENTITY,
    FOREIGN KEY (acuerdo, version) REFERENCES acuerdo_version,
    FOREIGN KEY (acuerdo, institucion) REFERENCES acuerdo_parte,
    FOREIGN KEY (constancia, acuerdo) REFERENCES acuerdo_constancia (id, acuerdo)
);

CREATE INDEX cambio_por_acuerdo ON cambio_de_acuerdo (acuerdo, orden);

CREATE TRIGGER historial_intacto BEFORE UPDATE OR DELETE OR TRUNCATE ON cambio_de_acuerdo
    FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_del_historial();

CREATE FUNCTION rechazar_borrado_de_acuerdo() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Un acuerdo no se borra: se da de baja' USING ERRCODE = 'restrict_violation';
END
$$;

CREATE TRIGGER acuerdo_sin_borrar BEFORE DELETE ON acuerdo
    FOR EACH STATEMENT EXECUTE FUNCTION rechazar_borrado_de_acuerdo();

-- Lo que aceptaron las partes no se edita: cambia su estado, o se borra el texto.
CREATE FUNCTION cuidar_version_de_acuerdo() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF (NEW.acuerdo, NEW.numero, NEW.vencimiento) IS DISTINCT FROM (OLD.acuerdo, OLD.numero, OLD.vencimiento)
            OR (NOT NEW.borrado AND NEW.proposito IS DISTINCT FROM OLD.proposito)
            OR (NEW.estado <> OLD.estado AND (OLD.estado, NEW.estado) NOT IN
                (('PENDIENTE', 'VIGENTE'), ('PENDIENTE', 'RECHAZADA'), ('VIGENTE', 'REEMPLAZADA'))) THEN
        RAISE EXCEPTION 'Una versión de un acuerdo no se edita' USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END
$$;

CREATE TRIGGER version_intacta BEFORE UPDATE ON acuerdo_version
    FOR EACH ROW EXECUTE FUNCTION cuidar_version_de_acuerdo();
