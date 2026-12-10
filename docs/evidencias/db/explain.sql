-- Evidencias de partition pruning para el informe (ADR-0004 / ADR-0012).
-- Ejecutar contra la base de datos con datos de prueba cargados.

-- ─── MPI: Partition pruning por rango de DNI ─────────────────────────────────
-- Un DNI que empieza con "7" debe ir solo a la partición p2 (70000000-MAXVALUE).

EXPLAIN (ANALYZE, BUFFERS, FORMAT TEXT)
SELECT vp.id_local, e.nombre, e.fhir_base_url
FROM mpi.vinculo_paciente  vp
JOIN mpi.establecimiento   e  ON e.id = vp.establecimiento_id
WHERE vp.dni = '71234567'
ORDER BY vp.ultima_atencion DESC;

-- Resultado esperado: "Partitions scanned: 1 (vinculo_paciente_p2)"
-- Partitions removed: 2 de las 3 particiones son descartadas por pruning.

-- ─── Audit: Partition pruning por rango de fecha ─────────────────────────────
-- Un filtro por mes (2026-11) solo debe escanear la partición acceso_2026_11.

EXPLAIN (ANALYZE, BUFFERS, FORMAT TEXT)
SELECT *
FROM audit.acceso
WHERE creado_en >= '2026-11-01'
  AND creado_en <  '2026-12-01';

-- Resultado esperado: "Partitions scanned: 1 (acceso_2026_11)"
-- acceso_default y los demás meses son removidos por pruning.

-- ─── Audit: Consulta de estadísticas diarias (patrón frecuente) ───────────────
EXPLAIN (ANALYZE, BUFFERS, FORMAT TEXT)
SELECT operacion, count(*) AS total
FROM audit.acceso
WHERE creado_en >= '2026-12-01'
  AND exitoso = true
GROUP BY operacion;
