-- Las funciones que nombra la guía provincial, y cómo se propone que una institución las cumpla o deje de cumplirlas.

ALTER TABLE funcion
    -- A quién se recurre donde nadie la cumple.
    ADD COLUMN respaldo text REFERENCES funcion ON UPDATE CASCADE,
    ADD CONSTRAINT respaldo_en_otra_funcion CHECK (respaldo <> codigo);

CREATE FUNCTION rechazar_respaldo_encadenado() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.respaldo IS NOT NULL AND EXISTS (SELECT FROM funcion f
            WHERE f.respaldo = NEW.codigo OR (f.codigo = NEW.respaldo AND f.respaldo IS NOT NULL)) THEN
        RAISE EXCEPTION 'Una función de respaldo no puede tener otra' USING ERRCODE = 'check_violation';
    END IF;
    RETURN NULL;
END
$$;

CREATE TRIGGER respaldo_sin_encadenar AFTER INSERT OR UPDATE ON funcion
    FOR EACH ROW EXECUTE FUNCTION rechazar_respaldo_encadenado();

-- El código sale del nombre con la regla de ValidadorDeArchivo. Las que ya estén quedan como están.
INSERT INTO funcion (codigo, nombre, siempre_visible) VALUES
    ('servicio-local', 'Servicio Local', false),
    ('servicio-zonal', 'Servicio Zonal', false),
    ('salud-mental-y-consumos', 'Salud mental y consumos', false),
    ('inspeccion-de-nivel-o-modalidad', 'Inspección de Nivel o Modalidad', false),
    ('inspeccion-de-psicologia-comunitaria-y-pedagogia-social',
        'Inspección de Psicología Comunitaria y Pedagogía Social', false),
    ('jefatura-distrital-de-educacion', 'Jefatura Distrital de Educación', false)
ON CONFLICT DO NOTHING;

-- El Servicio Zonal corresponde solo donde no hay Servicio Local (RN-01).
UPDATE funcion SET respaldo = 'servicio-zonal' WHERE codigo = 'servicio-local';

-- A los dos primeros CHECK los nombró PostgreSQL: son el de las clases y el de valor_visto.
ALTER TABLE propuesta
    ADD COLUMN funcion     text REFERENCES funcion ON UPDATE CASCADE,
    -- Vacías: territorio sin informar. Van acá y no en otra tabla para que contenido_borrado también las cuide.
    ADD COLUMN localidades text[],
    ADD COLUMN retira      boolean,
    DROP CONSTRAINT propuesta_clase_check,
    DROP CONSTRAINT propuesta_check7,
    DROP CONSTRAINT contenido_borrado,
    ADD CONSTRAINT clase_conocida CHECK (clase IN ('ALTA', 'DATO', 'ATRIBUTO', 'AVISO', 'COBERTURA')),
    ADD CONSTRAINT valor_visto_en_su_clase CHECK (valor_visto IS NULL OR clase IN ('ATRIBUTO', 'COBERTURA')),
    ADD CONSTRAINT funcion_en_su_clase CHECK (funcion IS NULL OR clase IN ('ALTA', 'COBERTURA')),
    ADD CONSTRAINT funcion_con_territorio CHECK ((funcion IS NULL) = (localidades IS NULL)),
    ADD CONSTRAINT localidades_sin_vacias CHECK (array_position(localidades, NULL) IS NULL),
    ADD CONSTRAINT retira_en_su_clase CHECK (retira IS NULL OR clase = 'COBERTURA'),
    ADD CONSTRAINT retira_sin_localidades CHECK (retira IS NOT TRUE OR cardinality(localidades) = 0),
    ADD CONSTRAINT cobertura_completa CHECK (
        estado = 'RECHAZADA' OR clase <> 'COBERTURA' OR num_nulls(funcion, retira) = 0),
    ADD CONSTRAINT contenido_borrado CHECK (
        CASE WHEN motivo IS NOT DISTINCT FROM 'DATOS_DE_UNA_PERSONA'
            THEN num_nonnulls(valor, valor_visto, nombre, localidad, tipo, direccion, funcion, localidades, retira,
                fuente_nombre, fuente_enlace, fuente_fecha, pedido, respuesta) = 0
            ELSE fuente_nombre IS NOT NULL END);
