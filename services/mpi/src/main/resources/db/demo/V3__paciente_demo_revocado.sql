-- Paciente sintético de la posta para demostrar consentimiento revocado.
INSERT INTO mpi.vinculo_paciente (dni, establecimiento_id, id_local, primera_atencion, ultima_atencion)
SELECT '70111222', id, 'POSTA-HC-000983', DATE '2026-03-04', DATE '2026-10-17'
FROM mpi.establecimiento WHERE codigo_renipress = 'POSTA0001'
ON CONFLICT (dni, establecimiento_id) DO NOTHING;
