-- Las que se cumplen para todo el partido y no localidad por localidad.

ALTER TABLE funcion ADD COLUMN distrital boolean NOT NULL DEFAULT false;

-- Si el directorio ya las trajo, quedan como están.
INSERT INTO funcion (codigo, nombre, siempre_visible) VALUES
    ('mediacion', 'Mediación', false),
    ('defensoria-del-pueblo', 'Defensoría del Pueblo', false)
ON CONFLICT DO NOTHING;

UPDATE funcion SET distrital = true WHERE codigo IN ('mediacion', 'defensoria-del-pueblo', 'jefatura-distrital-de-educacion',
    'inspeccion-de-nivel-o-modalidad', 'inspeccion-de-psicologia-comunitaria-y-pedagogia-social');
