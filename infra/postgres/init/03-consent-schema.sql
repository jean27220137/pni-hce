-- Esquema del Consent (desarrollo). En los servicios se migrará con Flyway.
CREATE SCHEMA IF NOT EXISTS consent;

CREATE TABLE consent.consentimiento (
    id                     UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    dni_hash               CHAR(64)    NOT NULL UNIQUE,
    estado                 VARCHAR(10) NOT NULL CHECK (estado IN ('GRANTED','REVOKED')),
    establecimiento_origen VARCHAR(20),
    observacion            TEXT,
    creado_en              TIMESTAMPTZ NOT NULL DEFAULT now(),
    actualizado_en         TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_consentimiento_hash ON consent.consentimiento (dni_hash);

-- Los consentimientos de prueba ya NO se pre-cargan aquí con SHA-256.
-- Desde CONS-RNF-01 (ADR-0007 rev.), el hash es HMAC-SHA256(DNI, pepper).
-- Los datos de prueba se re-registran en perfil dev vía PUT /api/v1/consent/pacientes/{dni}
-- o mediante ApplicationRunner con el pepper 'dev-pepper-pnihce-2026'.
