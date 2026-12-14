-- AUD-RNF-02: particionar audit.acceso por rango mensual de creado_en.
-- PostgreSQL requiere que la clave de partición sea parte de la PK.
-- PK cambia de (id) a (id, creado_en).

-- 1. Eliminar trigger e índices del tabla original
DROP TRIGGER  IF EXISTS tg_acceso_inmutable ON audit.acceso;
DROP INDEX    IF EXISTS audit.idx_acceso_dni;
DROP INDEX    IF EXISTS audit.idx_acceso_fecha;
DROP INDEX    IF EXISTS audit.idx_acceso_usuario;

-- 2. Renombrar tabla original para migración de datos
ALTER TABLE audit.acceso RENAME TO acceso_legacy;

-- 3. Crear tabla particionada con PK compuesta (id, creado_en)
CREATE TABLE audit.acceso (
    id                     UUID        NOT NULL DEFAULT gen_random_uuid(),
    dni_masked             VARCHAR(10) NOT NULL,
    usuario                VARCHAR(100),
    establecimiento_origen VARCHAR(20),
    renipress_consultado   VARCHAR(20) NOT NULL,
    operacion              VARCHAR(30) NOT NULL,
    exitoso                BOOLEAN     NOT NULL,
    detalle                TEXT,
    creado_en              TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (id, creado_en)
) PARTITION BY RANGE (creado_en);

-- 4. Partición DEFAULT para datos fuera del rango de las particiones nominadas
CREATE TABLE audit.acceso_default    PARTITION OF audit.acceso DEFAULT;

-- 5. Particiones mensuales (6 meses a partir de 2026-11)
CREATE TABLE audit.acceso_2026_11 PARTITION OF audit.acceso
    FOR VALUES FROM ('2026-11-01') TO ('2026-12-01');
CREATE TABLE audit.acceso_2026_12 PARTITION OF audit.acceso
    FOR VALUES FROM ('2026-12-01') TO ('2027-01-01');
CREATE TABLE audit.acceso_2027_01 PARTITION OF audit.acceso
    FOR VALUES FROM ('2027-01-01') TO ('2027-02-01');
CREATE TABLE audit.acceso_2027_02 PARTITION OF audit.acceso
    FOR VALUES FROM ('2027-02-01') TO ('2027-03-01');
CREATE TABLE audit.acceso_2027_03 PARTITION OF audit.acceso
    FOR VALUES FROM ('2027-03-01') TO ('2027-04-01');
CREATE TABLE audit.acceso_2027_04 PARTITION OF audit.acceso
    FOR VALUES FROM ('2027-04-01') TO ('2027-05-01');

-- 6. Migrar datos existentes
INSERT INTO audit.acceso (
    id, dni_masked, usuario, establecimiento_origen, renipress_consultado,
    operacion, exitoso, detalle, creado_en
)
SELECT
    id, dni_masked, usuario, establecimiento_origen, renipress_consultado,
    operacion, exitoso, detalle, creado_en
FROM audit.acceso_legacy;

-- 7. Eliminar tabla legada
DROP TABLE audit.acceso_legacy;

-- 8. Recrear trigger inmutable sobre la tabla particionada
--    (en PG 11+ los triggers de fila sobre el padre se propagan a las particiones)
CREATE TRIGGER tg_acceso_inmutable
BEFORE UPDATE OR DELETE ON audit.acceso
FOR EACH ROW EXECUTE FUNCTION audit.fn_acceso_inmutable();

-- 9. Índices para consultas frecuentes
CREATE INDEX idx_acceso_fecha_op ON audit.acceso (creado_en DESC, operacion);
CREATE INDEX idx_acceso_dni_v2   ON audit.acceso (dni_masked);
CREATE INDEX idx_acceso_usuario  ON audit.acceso (usuario);
