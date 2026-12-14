-- Pacientes adicionales para el guion de demostración ampliado.
-- En producción esta migración se omite con spring.flyway.target=2 o usando perfiles.

-- 72345678: Carlos Flores Quispe — Posta, GRANTED
INSERT INTO mpi.vinculo_paciente (dni, establecimiento_id, id_local, primera_atencion, ultima_atencion)
SELECT '72345678', id, 'POSTA-HC-000984', '2022-06-10', '2026-08-15'
FROM mpi.establecimiento WHERE codigo_renipress = 'POSTA0001'
ON CONFLICT (dni, establecimiento_id) DO NOTHING;

-- 73456789: Ana Medina Palomino — Posta, GRANTED
INSERT INTO mpi.vinculo_paciente (dni, establecimiento_id, id_local, primera_atencion, ultima_atencion)
SELECT '73456789', id, 'POSTA-HC-000985', '2026-09-15', '2026-11-03'
FROM mpi.establecimiento WHERE codigo_renipress = 'POSTA0001'
ON CONFLICT (dni, establecimiento_id) DO NOTHING;

-- 74567890: Raúl Palomino Ccente — Clínica, GRANTED
INSERT INTO mpi.vinculo_paciente (dni, establecimiento_id, id_local, primera_atencion, ultima_atencion)
SELECT '74567890', id, 'CLINI-HC-000103', '2024-02-14', '2026-10-20'
FROM mpi.establecimiento WHERE codigo_renipress = 'CLINI0001'
ON CONFLICT (dni, establecimiento_id) DO NOTHING;

-- 75678901: Luis Cárdenas Sulca — Posta, GRANTED
INSERT INTO mpi.vinculo_paciente (dni, establecimiento_id, id_local, primera_atencion, ultima_atencion)
SELECT '75678901', id, 'POSTA-HC-000986', '2019-05-10', '2026-10-22'
FROM mpi.establecimiento WHERE codigo_renipress = 'POSTA0001'
ON CONFLICT (dni, establecimiento_id) DO NOTHING;

-- 76789012: Sofía Huanca Ríos — Posta + Clínica, GRANTED en ambos
INSERT INTO mpi.vinculo_paciente (dni, establecimiento_id, id_local, primera_atencion, ultima_atencion)
SELECT '76789012', id, 'POSTA-HC-000987', '2026-07-01', '2026-11-08'
FROM mpi.establecimiento WHERE codigo_renipress = 'POSTA0001'
ON CONFLICT (dni, establecimiento_id) DO NOTHING;

INSERT INTO mpi.vinculo_paciente (dni, establecimiento_id, id_local, primera_atencion, ultima_atencion)
SELECT '76789012', id, 'CLINI-HC-000104', '2026-11-12', '2026-11-12'
FROM mpi.establecimiento WHERE codigo_renipress = 'CLINI0001'
ON CONFLICT (dni, establecimiento_id) DO NOTHING;
