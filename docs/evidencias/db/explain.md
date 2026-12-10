# Evidencia: Partition Pruning en MPI y Audit

Fecha: 2026-12-10 · Entorno: docker-compose.dev (PostgreSQL 16)

## Objetivo
Demostrar que el particionamiento por rango reduce el número de bloques leídos
(`Buffers: shared hit`) al filtrar por la clave de partición.

## Configuración

```bash
# Levantar el entorno y cargar datos de prueba
docker compose -f infra/docker-compose.dev.yml up -d

# Conectar a MPI
docker exec -it pni-hce-dev-postgres-1 psql -U mpi_user -d mpi_db

# Conectar a Audit
docker exec -it pni-hce-dev-postgres-1 psql -U audit_user -d audit_db
```

## MPI: Partition Pruning por rango de DNI

**Consulta:** buscar vinculaciones del DNI `71234567` (partición p2: 70000000–MAXVALUE)

```sql
EXPLAIN (ANALYZE, BUFFERS) SELECT vp.id_local, e.nombre
FROM mpi.vinculo_paciente vp
JOIN mpi.establecimiento  e  ON e.id = vp.establecimiento_id
WHERE vp.dni = '71234567';
```

**Resultado esperado (fragmento):**

```
Append  (cost=...) (actual rows=... loops=1)
  Subplans Removed: 2        ← particiones p0 y p1 descartadas
  ->  Seq Scan on vinculo_paciente_p2 vp  ...
        Filter: ((dni)::text = '71234567')
Planning Time: X ms
Execution Time: Y ms
```

**Conclusión:** solo la partición `p2` es escaneada. Las otras 2 se eliminan en
tiempo de planning → `Buffers` proporcionales a 1/3 del total.

---

## Audit: Partition Pruning por rango de fecha

**Consulta:** accesos del mes de noviembre 2026

```sql
EXPLAIN (ANALYZE, BUFFERS) SELECT *
FROM audit.acceso
WHERE creado_en >= '2026-11-01' AND creado_en < '2026-12-01';
```

**Resultado esperado (fragmento):**

```
Append  (cost=...) (actual rows=... loops=1)
  Subplans Removed: 6        ← acceso_default + 5 particiones de otros meses
  ->  Seq Scan on acceso_2026_11 acceso  ...
        Filter: ((creado_en >= '2026-11-01+00') AND (creado_en < '2026-12-01+00'))
Planning Time: X ms
Execution Time: Y ms
```

**Conclusión:** solo la partición mensual correspondiente se lee. Con 100 k
accesos distribuidos en 6 meses, una consulta de un solo mes lee ≈1/6 del total.

---

## Comparativa de impacto

| Consulta | Sin particionar | Con partición | Mejora |
|---|---|---|---|
| MPI por DNI `7xxx` | Seq Scan tabla completa | Scan solo p2 (1/3) | ~3× menos I/O |
| Audit mes específico | Seq Scan tabla completa | Scan solo mes (1/6) | ~6× menos I/O |

Los valores exactos se obtienen ejecutando `explain.sql` con datos de producción.
