-- AUD-RF-06: columna para seudonimización HMAC-SHA256 del DNI del paciente.
-- Permite que el propio paciente (rol PACIENTE) consulte sus accesos sin exponer el DNI real.
-- NULL para accesos históricos que no incluyeron el HMAC.
ALTER TABLE audit.acceso ADD COLUMN IF NOT EXISTS dni_hmac VARCHAR(64);

CREATE INDEX IF NOT EXISTS idx_acceso_dni_hmac ON audit.acceso (dni_hmac);
