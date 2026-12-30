-- Quién resolvió cada propuesta y qué cambió en el directorio.

ALTER TABLE propuesta
    ADD COLUMN resuelta_por uuid REFERENCES usuario,
    ADD COLUMN resuelta     timestamptz,
    ADD COLUMN motivo       text CHECK (motivo IN ('NO_SE_PUDO_COMPROBAR', 'YA_FIGURA', 'NO_CORRESPONDE',
        'DATOS_DE_UNA_PERSONA')),
    ALTER COLUMN fuente_nombre DROP NOT NULL,
    ADD CONSTRAINT resolucion_completa CHECK (
        CASE WHEN estado IN ('APROBADA', 'RECHAZADA') THEN num_nulls(resuelta_por, resuelta) = 0
            ELSE num_nonnulls(resuelta_por, resuelta) = 0 END),
    ADD CONSTRAINT rechazo_con_motivo CHECK ((motivo IS NOT NULL) = (estado = 'RECHAZADA')),
    -- La fuente falta solo si se borró, y si tenía datos de una persona no queda ningún texto (ADR 14).
    ADD CONSTRAINT contenido_borrado CHECK (
        CASE WHEN motivo IS NOT DISTINCT FROM 'DATOS_DE_UNA_PERSONA'
            THEN num_nonnulls(valor, valor_visto, nombre, localidad, tipo, direccion, fuente_nombre, fuente_enlace,
                fuente_fecha, pedido, respuesta) = 0
            ELSE fuente_nombre IS NOT NULL END);

CREATE INDEX propuesta_por_estado ON propuesta (estado, creada);

CREATE TABLE cambio (
    id              uuid PRIMARY KEY,
    institucion     uuid NOT NULL REFERENCES institucion,
    -- Cada propuesta se publica una sola vez.
    propuesta       uuid NOT NULL UNIQUE REFERENCES propuesta,
    -- «ALTA», un campo de la ficha o un atributo.
    que             text NOT NULL CHECK (btrim(que) <> ''),
    valor_anterior  text,
    valor_nuevo     text,
    vigencia        text NOT NULL CHECK (vigencia IN ('CONFIRMADO', 'POR_CONFIRMAR', 'DESCARTADO')),
    -- Copiada: el historial no cambia aunque cambie la ficha.
    fuente_nombre   text NOT NULL CHECK (btrim(fuente_nombre) <> ''),
    fuente_enlace   text CHECK (fuente_enlace ~* '^https?://'),
    fuente_fecha    text CHECK (fuente_fecha ~ '^[12][0-9]{3}(-[0-9]{2}-[0-9]{2})?$'),
    autor           uuid NOT NULL REFERENCES usuario,
    revisor         uuid NOT NULL REFERENCES usuario,
    -- El que tenía al aprobar: después puede cambiar.
    rol_del_revisor text NOT NULL CHECK (rol_del_revisor IN ('REVISION', 'ADMINISTRACION')),
    fecha           timestamptz NOT NULL,
    CHECK (num_nonnulls(valor_anterior, valor_nuevo) > 0)
);

CREATE INDEX cambio_por_institucion ON cambio (institucion, fecha);

CREATE FUNCTION rechazar_cambio_del_historial() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'El historial no se modifica ni se borra' USING ERRCODE = 'restrict_violation';
END
$$;

CREATE TRIGGER historial_intacto BEFORE UPDATE OR DELETE OR TRUNCATE ON cambio
    FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_del_historial();
