-- CONS-RNF-01: migración SHA-256 → HMAC-SHA256
-- HMAC-SHA256 no es computable en SQL sin la clave pepper; los hashes SHA-256
-- existentes no son compatibles con el nuevo esquema.
-- Los consentimientos existentes se eliminan. En el perfil 'dev' un
-- ApplicationRunner re-registra los datos de prueba con el hash HMAC correcto.
DELETE FROM consent.consentimiento;
