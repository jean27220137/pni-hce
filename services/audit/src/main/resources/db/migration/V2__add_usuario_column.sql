-- AUD-RF-04: trazabilidad por usuario autenticado (preferred_username del JWT)
ALTER TABLE audit.acceso ADD COLUMN usuario VARCHAR(100);

CREATE INDEX idx_acceso_usuario ON audit.acceso (usuario);
