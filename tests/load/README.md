# Pruebas de Carga — PNI-HCE

Directorio de scripts k6 para validar los requisitos no funcionales de rendimiento.

## Requisitos previos

```bash
# Instalar k6
# macOS: brew install k6
# Windows: winget install k6
# Linux: https://k6.io/docs/getting-started/installation/

k6 version
```

## Preparar datos de carga

Antes de ejecutar las pruebas, generar los 100,000 vínculos y consentimientos de prueba:

```bash
# 1. Levantar la infraestructura
docker compose -f infra/docker-compose.dev.yml up -d

# 2. Generar datos en MPI (crea tests/load/data/dnis.csv)
cd services/mpi
mvn spring-boot:run -Dspring-boot.run.profiles=load

# 3. Generar consentimientos
cd services/consent
mvn spring-boot:run -Dspring-boot.run.profiles=load
```

## Scripts disponibles

| Script | Servicio | Requisito |
|---|---|---|
| `mpi-load-test.js` | MPI | MPI-RNF-01: p95 < 200ms (caché), < 500ms (DB) |
| `consent-load-test.js` | Consent | CONS-RNF-01: p95 < 100ms |
| `historia-load-test.js` | Gateway | GW-RNF-01: p95 < 2000ms |
| `cache-comparison.js` | MPI | Comparación hit vs miss |

## Ejecutar en local (perfil dev)

```bash
# Escenario load (default): rampa a 50 VUs en 5 min
k6 run tests/load/mpi-load-test.js

# Escenario stress: hasta 300 VUs
k6 run --env SCENARIO=stress tests/load/mpi-load-test.js

# Escenario spike: 10→200→10 en 1 min
k6 run --env SCENARIO=spike tests/load/mpi-load-test.js

# Comparación caché
k6 run tests/load/cache-comparison.js
```

## Ejecutar en Azure (perfil prod)

```bash
# Configurar variables de entorno (no hardcodear en el script)
export MPI_URL=https://mpi.pnihce.xyz
export CONSENT_URL=https://consent.pnihce.xyz
export GATEWAY_URL=https://gateway.pnihce.xyz
export KC_URL=https://auth.pnihce.xyz
export KC_USER=medico-prod
export KC_PASS=<contraseña>

# MPI — load
k6 run --env PROFILE=prod --env SCENARIO=load \
       --env MPI_URL=$MPI_URL --env KC_URL=$KC_URL \
       --env KC_USER=$KC_USER --env KC_PASS=$KC_PASS \
       tests/load/mpi-load-test.js

# Consent — load
k6 run --env PROFILE=prod --env SCENARIO=load \
       --env CONSENT_URL=$CONSENT_URL --env KC_URL=$KC_URL \
       --env KC_USER=$KC_USER --env KC_PASS=$KC_PASS \
       tests/load/consent-load-test.js

# Gateway — load
k6 run --env PROFILE=prod --env SCENARIO=load \
       --env GATEWAY_URL=$GATEWAY_URL --env KC_URL=$KC_URL \
       --env KC_USER=$KC_USER --env KC_PASS=$KC_PASS \
       tests/load/historia-load-test.js

# Comparación caché
k6 run --env PROFILE=prod \
       --env MPI_URL=$MPI_URL --env KC_URL=$KC_URL \
       --env KC_USER=$KC_USER --env KC_PASS=$KC_PASS \
       tests/load/cache-comparison.js
```

## Resultados

Los resultados se guardan en `tests/load/results/` con el formato:

```
<script>-<scenario>-<fecha>.json
<script>-<scenario>-<fecha>.html
```

## Thresholds (pasan/fallan la prueba)

| Script | Metric | Threshold |
|---|---|---|
| MPI | `latency_cache_ms` p95 | < 200 ms |
| MPI | `latency_db_ms` p95 | < 500 ms |
| Consent | `latency_consulta_ms` p95 | < 100 ms |
| Gateway | `latency_historia_ms` p95 | < 2000 ms |
| Todos | `error_rate` | < 1% |

## Comprobación corta para el ensayo

Con el perfil de demo y las dos sedes activas, este escenario comprueba por el Gateway la localización, el consentimiento otorgado y las dos firmas de la historia. Usa un paciente sintético fijo, por lo que favorece la caché caliente y sirve como prueba de regresión antes de grabar.

```bash
k6 run -e DEMO_VUS=25 -e DEMO_DURATION=45s tests/load/demo-smoke.js
```

El archivo de salida por defecto es `tests/load/results/demo-smoke.json`. Usa `DEMO_SUMMARY` para elegir una ruta distinta. Los objetivos del escenario de capacidad siguen en los SPEC.
