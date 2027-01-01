-- Mantener los recorridos desde la web. Lo que impide cambiar uno publicado está en V6.

-- Se conserva al copiar una versión: dice qué paso es cada uno aunque se corrija o se mueva. Agregar la columna con un
-- valor no dispara las reglas de V6, así que también la reciben los publicados.
ALTER TABLE paso ADD COLUMN clave uuid NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE paso ADD CONSTRAINT paso_una_vez_por_recorrido UNIQUE (recorrido, clave);

-- Aumenta cada vez que se guarda el borrador.
ALTER TABLE recorrido ADD COLUMN edicion integer NOT NULL DEFAULT 1 CHECK (edicion > 0);

-- Qué cuenta hizo cada cosa. Quién lo validó es un cargo y está en el recorrido.
CREATE TABLE cambio_de_recorrido (
    id        uuid PRIMARY KEY,
    recorrido uuid NOT NULL REFERENCES recorrido,
    que       text NOT NULL CHECK (que IN ('CREACION', 'PUBLICACION', 'RETIRO')),
    usuario   uuid NOT NULL REFERENCES usuario,
    -- El que tenía al hacerlo: después puede cambiar.
    rol       text NOT NULL CHECK (rol IN ('CONSULTA', 'REVISION', 'ADMINISTRACION')),
    fecha     timestamptz NOT NULL,
    orden     bigint GENERATED ALWAYS AS IDENTITY
);

CREATE INDEX cambio_por_recorrido ON cambio_de_recorrido (recorrido, orden);

CREATE TRIGGER historial_intacto BEFORE UPDATE OR DELETE OR TRUNCATE ON cambio_de_recorrido
    FOR EACH STATEMENT EXECUTE FUNCTION rechazar_cambio_del_historial();
