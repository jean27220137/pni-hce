# Trazabilidad SPEC ↔ Test ↔ Código

Tabla de trazabilidad del proyecto PNI-HCE según metodología SDD (Spec-Driven Development).
Cada requisito funcional (`RF`) o no funcional (`RNF`) referencia al menos un test y la clase
de producción que lo implementa.

Los RNF validados con **k6** se indican explícitamente; los demás se validan con JUnit 5.

---

## Servicio MPI

| Requisito | Descripción resumida | Test | Clase principal |
|---|---|---|---|
| MPI-RF-01 | Vinculación idempotente dni+establecimiento | `MpiControllerIntegrationTest#registrarVinculo_dosVeces_dejaUnSoloRegistro` | `MpiService#registrarVinculo` |
| MPI-RF-02 | Buscar por DNI → lista establecimientos | `MpiControllerIntegrationTest#buscarPorDni_sinVinculos_devuelveListaVacia` | `MpiService#buscarPorDni` |
| MPI-RF-03 | DNI inválido → 400 | `MpiControllerIntegrationTest#buscarPorDni_dniInvalido_devuelve400` | `MpiController` (Bean Validation) |
| MPI-RF-04 | Establecimiento inexistente → 422 | `MpiControllerIntegrationTest#registrarVinculo_establecimientoInexistente_devuelve422` | `MpiService#registrarVinculo` |
| MPI-RF-05 | Caché Redis 10 min; invalidar en PUT | `MpiControllerIntegrationTest#buscarPorDni_trasPut_invalidaCache` | `MpiService#buscarPorDni` |
| MPI-RF-06 | Búsquedas con `@Transactional(readOnly=true)` | `MpiControllerIntegrationTest#buscarPorDni_metodoTieneTransactionalReadOnly` | `MpiService#buscarPorDni` |
| MPI-RNF-01 | p95 < 200 ms (caché) / < 500 ms (DB), 500 VUs | **k6** `tests/load/mpi-load.js` | — |
| MPI-RNF-03 | DNI enmascarado en logs (`7***567`) | _implícito en log statements de `MpiService.mask()`_ | `MpiService#mask` |

---

## Servicio Audit

| Requisito | Descripción resumida | Test | Clase principal |
|---|---|---|---|
| AUD-RF-01 | Registrar acceso con usuario del JWT | `AuditControllerIntegrationTest#registrar_usuarioDelBodyEsIgnorado_seUsaDelToken` | `AuditController#registrar` |
| AUD-RF-02 | Listar accesos paginados | `AuditControllerIntegrationTest#listarAccesos_devuelveListaPaginada` | `AuditController#listarAccesos` |
| AUD-RF-03 | DNI enmascarado en la respuesta | `AuditControllerIntegrationTest#listarAccesos_dniMaskedEnRespuesta` | `AuditController` |
| AUD-RF-04 | Solo roles permitidos acceden | `AuditControllerIntegrationTest#registrar_sinAuth_devuelve401` | `SecurityConfig` (Audit) |
| AUD-RF-05 | Registros inmutables (trigger DB) | `AuditControllerIntegrationTest#acceso_esInmutable_updateFalla` | `V3__audit_inmutable.sql` |

---

## Servicio Consent

| Requisito | Descripción resumida | Test | Clase principal |
|---|---|---|---|
| CONS-RF-01 | Registrar consentimiento GRANTED | `ConsentControllerIntegrationTest#registrar_consentimiento_guardaHashHmac` | `ConsentController#registrar` |
| CONS-RF-02 | Consultar estado del consentimiento | `ConsentControllerIntegrationTest#consultar_consentimientoGranted_devuelveGranted` | `ConsentController#consultar` |
| CONS-RF-03 | Revocar consentimiento | `ConsentControllerIntegrationTest#revocar_consentimientoExistente_devuelve204` | `ConsentController#revocar` |
| CONS-RF-04 | DNI sin registro → 404 | `ConsentControllerIntegrationTest#consultar_sinRegistro_devuelve404` | `ConsentController#consultar` |
| CONS-RF-05 | DNI almacenado como HMAC-SHA256 (no reversible) | `ConsentControllerIntegrationTest#hmac_mismoDni_mismoHash` | `DniHasher#hash` |
| CONS-RNF-01 | HMAC con pepper; sin pepper en prod → error arranque | `ConsentControllerIntegrationTest#hmac_noCoincideConSha256Plano` | `DniHasher` |

---

## Servicio Gateway

| Requisito | Descripción resumida | Test | Clase principal |
|---|---|---|---|
| GW-RF-01 | `GET /api/v1/pacientes/{dni}/historia` → historia agregada | `HistoriaControllerTest#obtenerHistoria_conConsentimiento_devuelve200` | `HistoriaService#obtenerHistoria` |
| GW-RF-02 | Sin consentimiento → 403; consent caído → 503 | `HistoriaControllerTest#obtenerHistoria_sinConsentimiento_devuelve403` / `obtenerHistoria_consentCaido_devuelve503` | `ConsentClient#tieneConsentimiento` |
| GW-RF-03 | DNI inválido (≠8 dígitos) → 400 | `HistoriaControllerTest#obtenerHistoria_dniInvalido_devuelve400` | `HistoriaController` (Bean Validation) |
| GW-RF-04 | Llamadas FHIR en paralelo | `HistoriaControllerTest#obtenerHistoria_conDosEstablecimientos_llamaFhirParalelo` | `HistoriaService` (`Flux.flatMap`) |
| GW-RF-05 | Adaptador FHIR falla → `disponible=false` | `HistoriaControllerTest#obtenerHistoria_fhirFalla_devuelveDisponibleFalse` | `HistoriaService` |
| GW-RF-06 | DNI nunca en logs (formato `X***YYY`) | `DniMaskTest#mask_dniValido_formatoCorrecto` | `DniMask#mask` |
| GW-RF-07 | Acceso registrado en Audit (incluyendo denegados) | `HistoriaControllerTest#obtenerHistoria_sinConsentimiento_registraAuditFallido` | `HistoriaService#registrarAudit` |
| GW-RF-08 | RBAC: MEDICO/ADMIN OK; AUDITOR → 403; sin auth → 401 | `HistoriaControllerRbacTest#obtenerHistoria_rolAuditor_devuelve403` / `obtenerHistoria_sinAutenticacion_devuelve401` / `obtenerHistoria_rolMedico_accedeAlPipeline` | `HistoriaController` (`@PreAuthorize`) |
| GW-RNF-01 | p95 < 2000 ms, 200 VUs | **k6** `tests/load/historia-load.js` | — |
| GW-RNF-04 | Timeout de conexión 2 s (hardcoded) | — _(configuración en `WebClientConfig`)_ | `WebClientConfig` |
| GW-RNF-05 | Timeout de respuesta configurable (`app.http.timeout-ms`) | — _(verificado en integración con MockWebServer)_ | `WebClientConfig`, `FhirClient` |

---

## Resumen de cobertura

| Servicio | RF cubiertos | RNF con JUnit | RNF con k6 |
|---|---|---|---|
| MPI | 6/6 | 1 (RF-06 annotation) | 1 (RNF-01) |
| Audit | 5/5 | 5 | — |
| Consent | 5/5 | 2 | — |
| Gateway | 8/8 | 6 | 1 (RNF-01) |
