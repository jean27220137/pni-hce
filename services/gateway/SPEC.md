# SPEC — Gateway (Orquestador de Historia Clínica)

- **Versión:** 0.1 · **Estado:** Borrador
- **Paquete:** `pe.edu.unsch.pnihce.gateway`
- **Puerto (dev):** 8080

## 1. Propósito
Punto único de entrada para los clientes (frontend, apps móviles). Orquesta el flujo: valida consentimiento → consulta MPI → llama en paralelo a los adaptadores FHIR → agrega respuesta. Nunca almacena información clínica.

## 2. Flujo principal

```
Cliente → GET /api/v1/pacientes/{dni}/historia
  1. ConsentClient.tieneConsentimiento(dni)
     → false: 403 Forbidden (ProblemDetail)
  2. MpiClient.buscarEstablecimientos(dni)
     → lista de establecimientos con fhirBaseUrl + idLocal
  3. Flux.flatMap: FhirClient.getSummary(fhirBaseUrl, idLocal) [paralelo]
     → disponible=true con bundle, o disponible=false si falla
  4. AuditClient.registrar(dniMasked, renipress, exitoso) [fire-and-forget]
  5. HistoriaResponse con lista de EstablecimientoResumen
```

## 3. Requisitos funcionales

| ID | Descripción |
|---|---|
| GW-RF-01 | `GET /api/v1/pacientes/{dni}/historia` devuelve la historia agregada. |
| GW-RF-02 | Si el paciente no tiene consentimiento registrado (404 del servicio consent) o su estado es REVOKED, devuelve 403. Si el servicio consent no está disponible (5xx/timeout), devuelve 503 (fail-closed). |
| GW-RF-03 | DNI debe tener exactamente 8 dígitos; si no, 400 con ProblemDetail. |
| GW-RF-04 | Las llamadas a los adaptadores FHIR se ejecutan en paralelo. |
| GW-RF-05 | Si un adaptador FHIR falla, el establecimiento aparece con `disponible=false` (soft circuit break). |
| GW-RF-06 | El DNI nunca se registra en logs: solo la forma enmascarada. |
| GW-RF-07 | Cada acceso queda registrado en el servicio Audit (fire-and-forget), incluyendo accesos denegados. |
| GW-RF-08 | Solo usuarios con roles MEDICO, ADMIN_ESTABLECIMIENTO o ADMIN_PLATAFORMA pueden consultar historias; AUDITOR → 403. |

## 3b. Rutas proxy (punto de entrada único — ADR-0008)

El Gateway es el único punto de entrada del frontend. Además de orquestar la historia clínica,
actúa como proxy transparente propagando el token Bearer al servicio destino.

| ID | Ruta | Destino | Roles |
|---|---|---|---|
| GW-RF-09 | `GET/PUT /api/v1/mpi/**` | Servicio MPI | MEDICO, ADMIN_EST, ADMIN_PLATAFORMA (escritura: + SERVICIO) |
| GW-RF-10 | `GET/PUT /api/v1/consent/**` | Servicio Consent | Lectura: auth; Escritura: MEDICO, ADMIN_EST, ADMIN_PLATAFORMA |
| GW-RF-11 | `GET /api/v1/audit/accesos` | Servicio Audit | AUDITOR, ADMIN_PLATAFORMA |
| GW-RF-11 | `GET /api/v1/audit/estadisticas` | Servicio Audit | Cualquier auth |
| GW-RF-12 | `GET /api/v1/audit/mis-accesos` | Servicio Audit | PACIENTE, ADMIN_PLATAFORMA |
| GW-RF-13 | El proxy conserva el estado y las cabeceras de extremo a extremo, junto con el cuerpo de las rutas que lo exponen. Tomcat decide cómo enmarcar cada respuesta HTTP al cliente. |

## 4. Requisitos no funcionales

| ID | Descripción |
|---|---|
| GW-RNF-01 | Tiempo de respuesta p95 < 2000ms con todos los adaptadores disponibles (200 VUs). **[Validado con k6: `tests/load/historia-load.js`]** |
| GW-RNF-02 | El fallo del servicio Audit no bloquea la respuesta al usuario (fire-and-forget). El fallo del servicio Consent retorna 503 (fail-closed: datos de salud requieren consentimiento verificable). **[JUnit: `HistoriaControllerTest#obtenerHistoria_consentCaido_devuelve503`]** |
| GW-RNF-03 | Virtual threads habilitados (`spring.threads.virtual.enabled=true`). **[Configuración en `application.properties`]** |
| GW-RNF-04 | Timeout de conexión a servicios downstream: 2 s (hardcoded). **[Configuración en `WebClientConfig`]** |
| GW-RNF-05 | Timeout de respuesta a servicios downstream: configurable via `app.http.timeout-ms` (default 5 s). **[Configuración en `WebClientConfig` / `FhirClient`]** |
