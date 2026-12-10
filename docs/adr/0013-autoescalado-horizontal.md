# ADR-0013: Autoescalado Horizontal en Azure Container Apps

- **Estado:** Aceptado
- **Fecha:** 2026-12-10
- **Autor:** Jean Pool

## Contexto

El prototipo PNI-HCE se despliega en Azure Container Apps, que soporta
autoescalado nativo mediante reglas de escalado (*scale rules*). Se necesita
escalar horizontalmente los microservicios (MPI, Audit, Consent, Gateway) bajo
carga sin intervención manual, dentro del presupuesto del piloto.

Los Container Apps de Azure soportan tres tipos de reglas de escalado:
1. **CPU/Memoria**: escala cuando el uso de CPU o memoria supera un umbral.
2. **HTTP concurrency** (nativo): escala cuando el número de peticiones
   concurrentes en cola supera un umbral. Azure gestiona el KEDA scaler
   internamente.
3. **Réplicas fijas**: se configura un número fijo (`--min == --max`).

## Decisión

Se elige **HTTP concurrency** con los siguientes parámetros:

| Parámetro | Valor | Justificación |
|---|---|---|
| `--min-replicas` | 1 | Mantiene una instancia activa; evita cold start de ~15s que degradaría el p95 |
| `--max-replicas` | 5 | HikariCP dimensionado: 3 sv × 5 réplicas × 5 conex = 75 ≤ 107 (ADR-0004) |
| `--scale-rule-http-concurrency` | 30 | Azure añade réplica cuando >30 peticiones esperan; empírico para t3.medium |
| `--cpu` | 0.5 vCPU | Perfil mínimo de Container Apps (Consumption plan) |
| `--memory` | 1 GiB | Requerimiento mínimo de JVM con `-Xmx512m` |

La configuración se aplica con `infra/deploy/configure-scaling.sh` (idempotente)
y NO se sobreescribe en `deploy-azure.sh` (que solo actualiza la imagen).

## Alternativas consideradas

### Alternativa 1: Escalado por CPU (descartada)
- CPU al 70% → escalar.
- **Problema:** JVM tiene GC que dispara picos de CPU que no reflejan carga real de peticiones. Generaría escalado espurio y oscilación.

### Alternativa 2: Réplicas fijas (3)
- Simple y predecible.
- **Problema:** 3 réplicas siempre activas × 4 servicios = 12 Container App instances. Con el plan Consumption, costo ≈ 3× mayor que min=1. Durante carga baja (noche), se desperdician recursos.

### Alternativa 3: HTTP concurrency = 10 (más agresivo)
- Escalaría antes, dando menor latencia bajo carga.
- **Problema:** Puede exceder `max_connections` de PostgreSQL si hay picos simultáneos en múltiples servicios antes de que HikariCP haga back-pressure.

## Consecuencias

- (+) La demo de k6 en Azure mostrará en Azure Monitor el escalado en tiempo real
  (réplicas 1 → N → 1 según la carga de k6).
- (+) Costo casi cero en horas de baja actividad (min=1 réplica).
- (+) La regla HTTP es más precisa que CPU para workloads I/O-bound (JPA + Redis).
- (−) Cold start de ~8s en la primera petición después de inactividad prolongada
  (si Azure decide pausar la réplica única). Aceptable para un piloto.
- (−) El escalado tiene latencia de ~30s en Azure; picos muy abruptos (spike)
  verán latencia elevada durante ese intervalo.
