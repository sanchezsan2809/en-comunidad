-- Qué hacer ante una situación. El contenido llega de resources/recorridos/, como borrador.
-- Acá no hay nada de lo que se consulta: ni la escuela, ni lo que se contestó, ni cuántas veces (ADR 12).

CREATE TABLE situacion (
    codigo     text PRIMARY KEY CHECK (codigo ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    nombre     text NOT NULL CHECK (btrim(nombre) <> ''),
    aclaracion text CHECK (btrim(aclaracion) <> '')
);

CREATE TABLE recorrido (
    id            uuid PRIMARY KEY,
    situacion     text NOT NULL REFERENCES situacion,
    version       integer NOT NULL CHECK (version > 0),
    estado        text NOT NULL CHECK (estado IN ('BORRADOR', 'PUBLICADO', 'RETIRADO')),
    fuente_nombre text NOT NULL CHECK (btrim(fuente_nombre) <> ''),
    fuente_enlace text CHECK (fuente_enlace ~* '^https?://'),
    fuente_fecha  text CHECK (fuente_fecha ~ '^[12][0-9]{3}(-[0-9]{2}-[0-9]{2})?$'),
    -- Un cargo, nunca un nombre.
    validado_por  text CHECK (btrim(validado_por) <> ''),
    validado      date,
    UNIQUE (situacion, version),
    CONSTRAINT validado_salvo_borrador CHECK (
        num_nonnulls(validado_por, validado) = CASE estado WHEN 'BORRADOR' THEN 0 ELSE 2 END)
);

CREATE UNIQUE INDEX un_publicado_por_situacion ON recorrido (situacion) WHERE estado = 'PUBLICADO';

CREATE TABLE paso (
    id                        uuid PRIMARY KEY,
    recorrido                 uuid NOT NULL REFERENCES recorrido,
    orden                     integer NOT NULL CHECK (orden > 0),
    accion                    text NOT NULL CHECK (btrim(accion) <> ''),
    -- La impresa, no la del archivo.
    pagina                    integer NOT NULL CHECK (pagina > 0),
    -- Cuándo corresponde. Una columna vacía admite cualquier caso.
    edad                      text CHECK (edad IN ('MENOR_DE_18', 'ADULTA')),
    gestion                   text CHECK (gestion IN ('ESTATAL', 'COMUNITARIA', 'PRIVADA')),
    con_equipo_de_orientacion boolean,
    destino                   text REFERENCES funcion,
    UNIQUE (recorrido, orden)
);

CREATE TABLE paso_tener_a_mano (
    paso  uuid NOT NULL REFERENCES paso,
    orden integer NOT NULL CHECK (orden > 0),
    texto text NOT NULL CHECK (btrim(texto) <> ''),
    PRIMARY KEY (paso, orden)
);

CREATE TABLE recorrido_cuidado (
    recorrido uuid NOT NULL REFERENCES recorrido,
    orden     integer NOT NULL CHECK (orden > 0),
    texto     text NOT NULL CHECK (btrim(texto) <> ''),
    pagina    integer NOT NULL CHECK (pagina > 0),
    PRIMARY KEY (recorrido, orden)
);

-- Lo que alguien validó no cambia: para corregirlo se hace otra versión (ADR 15).
CREATE FUNCTION cuidar_recorrido() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        IF NEW.estado <> 'BORRADOR' THEN
            RAISE EXCEPTION 'Un recorrido empieza como borrador' USING ERRCODE = 'check_violation';
        END IF;
        RETURN NEW;
    END IF;
    IF TG_OP = 'UPDATE' THEN
        IF (OLD.estado = 'BORRADOR' AND NEW.estado <> 'RETIRADO')
                OR (OLD.estado = 'PUBLICADO' AND NEW.estado = 'RETIRADO'
                    AND to_jsonb(NEW) - 'estado' = to_jsonb(OLD) - 'estado') THEN
            RETURN NEW;
        END IF;
    ELSIF OLD.estado = 'BORRADOR' THEN
        RETURN OLD;
    END IF;
    RAISE EXCEPTION 'Un recorrido que ya no es borrador no se cambia' USING ERRCODE = 'check_violation';
END
$$;

CREATE TRIGGER recorrido_inmutable BEFORE INSERT OR UPDATE OR DELETE ON recorrido
    FOR EACH ROW EXECUTE FUNCTION cuidar_recorrido();

-- Bloquea el recorrido hasta que termine la transacción: si no, se podría publicar mientras se cambia un paso.
CREATE FUNCTION exigir_borrador(cual uuid) RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    actual text;
BEGIN
    SELECT estado INTO actual FROM recorrido WHERE id = cual FOR SHARE;
    IF actual <> 'BORRADOR' THEN
        RAISE EXCEPTION 'Un recorrido que ya no es borrador no se cambia' USING ERRCODE = 'check_violation';
    END IF;
END
$$;

CREATE FUNCTION cuidar_contenido() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP <> 'INSERT' THEN
        PERFORM exigir_borrador(OLD.recorrido);
    END IF;
    IF TG_OP <> 'DELETE' THEN
        PERFORM exigir_borrador(NEW.recorrido);
        RETURN NEW;
    END IF;
    RETURN OLD;
END
$$;

CREATE TRIGGER paso_inmutable BEFORE INSERT OR UPDATE OR DELETE ON paso
    FOR EACH ROW EXECUTE FUNCTION cuidar_contenido();
CREATE TRIGGER cuidado_inmutable BEFORE INSERT OR UPDATE OR DELETE ON recorrido_cuidado
    FOR EACH ROW EXECUTE FUNCTION cuidar_contenido();

CREATE FUNCTION cuidar_tener_a_mano() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP <> 'INSERT' THEN
        PERFORM exigir_borrador((SELECT recorrido FROM paso WHERE id = OLD.paso));
    END IF;
    IF TG_OP <> 'DELETE' THEN
        PERFORM exigir_borrador((SELECT recorrido FROM paso WHERE id = NEW.paso));
        RETURN NEW;
    END IF;
    RETURN OLD;
END
$$;

CREATE TRIGGER tener_a_mano_inmutable BEFORE INSERT OR UPDATE OR DELETE ON paso_tener_a_mano
    FOR EACH ROW EXECUTE FUNCTION cuidar_tener_a_mano();
