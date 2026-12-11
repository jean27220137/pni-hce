# Requerimientos del piloto PNI-HCE

## Problema y objetivos

Una posta del MINSA y una clínica privada conservan historias fragmentadas. Durante una atención, el profesional necesita saber dónde existen antecedentes y consultar su contenido con autorización. La duplicación de exámenes y el riesgo de decidir con información incompleta motivan el piloto. **[VERIFICAR]** El repositorio no cuantifica estos problemas ni mide su reducción en pacientes reales. [Alcance territorial](adr/0001-alcance-piloto-ayacucho.md)

**Objetivo general.** Demostrar, en dos establecimientos simulados de Ayacucho, la consulta federada de información clínica mediante FHIR R4, con consentimiento y trazabilidad.

**Objetivos específicos.** Localizar los establecimientos mediante el MPI, consultar sus resúmenes en paralelo, mostrar la procedencia y firma de cada respuesta, denegar la consulta si falta consentimiento y permitir que el paciente revise quién accedió. Medir latencia y disponibilidad bajo carga reproducible.

## Actores y alcance

| Actor | Responsabilidad |
|---|---|
| Médico | Busca pacientes, gestiona consentimiento y consulta historia. |
| Administrador de establecimiento | Opera las funciones clínicas habilitadas por rol. |
| Administrador de plataforma | Gestiona el portal y accede a las funciones administrativas y de auditoría autorizadas. |
| Auditor | Revisa registros y resultados de acceso. |
| Paciente | Consulta sus accesos con el DNI asociado a su identidad. |
| Sistemas externos | Keycloak autentica. Posta y clínica exponen resúmenes FHIR. Los simuladores RENIEC y CMP apoyan la validación de identidad y credenciales profesionales. |

El piloto incluye índice de vínculos, consentimiento, auditoría, identidad, adaptadores y portal. Los documentos clínicos permanecen en el establecimiento de origen. Quedan fuera la implantación nacional, el repositorio de respaldo del RENHICE, la integración real con registros o certificados oficiales, Kafka, AKS y el chatbot. [Modelo federado](adr/0002-modelo-federado.md) · [Firma del prototipo](adr/0010-firma-digital-pluggable.md)

## Historias de usuario y criterios de aceptación

Los criterios expresan el resultado exigido. La evidencia disponible se registra en el [índice de evaluación](evidencias/README.md).

| Como actor, quiero… | Given (dado) | When (cuando) | Then (entonces) |
|---|---|---|---|
| Médico: localizar antecedentes | DNI válido vinculado a dos sedes | Busco el DNI | Obtengo las sedes por última atención descendente. Un DNI inválido produce 400. |
| Médico: consultar una historia autorizada | Consentimiento GRANTED y dos vínculos | Abro Historia | El Gateway agrega los resúmenes disponibles. Si una sede falla, la otra sigue visible. |
| Médico: otorgar o revocar | Paciente identificado | Otorgo consentimiento o confirmo su revocación | El estado se persiste y la caché previa se invalida. Tras REVOKED la historia devuelve 403; si Consent no responde, 503. |
| Auditor: identificar un acceso | Un médico autenticado acaba de consultar | Filtro los accesos | Aparece un evento atribuible al médico, con DNI enmascarado, fecha, sede y resultado. |
| Paciente: saber quién consultó | Token con claim dni y un evento con HMAC coincidente | Abro Mis accesos | Solo veo eventos propios, ordenados del más reciente al más antiguo. |
| Establecimiento: dar de alta un vínculo | Existe el establecimiento y el cliente de servicio autorizado | Registro una atención | El vínculo se puede recuperar en el MPI. La divergencia de roles actual queda descrita en [alta MPI](analisis-diseno.md#alta-automática). |

## Marco legal peruano

| Referencia | Relación con el diseño y límite de la evidencia |
|---|---|
| Ley 29733, Ley de Protección de Datos Personales | El diseño reduce la exposición del DNI en Consent y Audit mediante HMAC, enmascaramiento y control de acceso. MPI necesita el DNI para localizar vínculos. Los controles técnicos por sí solos no acreditan cumplimiento integral. |
| Ley 30024, Registro Nacional de Historias Clínicas Electrónicas | El piloto demuestra intercambio federado y verificación técnica de firma con PKI de prueba. El alcance y las limitaciones de la firma están documentados en [ADR-0005](adr/0005-firma-digital.md). |
| **[VERIFICAR]** Reglamento de la Ley 30024 | D.S. 009-2017-SA. Contrastar el texto consolidado, sus modificatorias y los artículos aplicables antes de la entrega. La cita del reglamento procede de una fuente externa al repositorio. [Publicación del MINSA](https://www.gob.pe/institucion/minsa/normas-legales/190005-009-2017-sa) |

## Catálogo consolidado de RF y RNF

Se conserva la numeración de los cinco SPEC, incluido GW-RF-11, asignado allí a dos rutas. Los valores de rendimiento son metas. Para contrastar MPI-RF-06, la interfaz y el alta por simulador con el código actual, véanse [escalabilidad](escalabilidad.md), [análisis](analisis-diseno.md) y [evidencias](evidencias/README.md).

### [frontend](../frontend/SPEC.md)

| ID del SPEC | Requisito |
|---|---|
| UI-RF-01 | Autenticación OIDC con Keycloak (PKCE S256). El token se renueva automáticamente. |
| UI-RF-02 | Buscar paciente por DNI y ver en qué establecimientos tiene historial (rol MEDICO/ADMIN_EST/ADMIN_PLATAFORMA). |
| UI-RF-03 | Ver historia clínica agregada con secciones FHIR (Patient, Condition, AllergyIntolerance, MedicationStatement, Encounter, Observation) por establecimiento. JSON FHIR crudo en panel colapsable. |
| UI-RF-04 | Gestionar consentimiento: otorgar o revocar. Revocar requiere confirmación explícita. |
| UI-RF-05 | Rol PACIENTE: ver listado de accesos propios (`GET /api/v1/audit/mis-accesos`). DNI enmascarado en listados. |
| UI-RF-06 | Auditoría paginada con filtros de fecha/operación/resultado (rol AUDITOR/ADMIN_PLATAFORMA). |
| UI-RF-07 | Dashboard con estadísticas: establecimientos activos, pacientes indexados, accesos hoy. |
| UI-RNF-01 | Componente reutilizable `estado-vista`: loading (skeleton), vacío, error con reintentar, sin permisos. Se usa en todas las vistas. |
| UI-RNF-02 | Badge de firma (válida/inválida/sin firma) con tooltip: firmante, CMP, vigencia del certificado. |
| UI-RNF-03 | Establecimiento sin respuesta FHIR: tarjeta "No disponible" sin romper la vista. |
| UI-RNF-04 | Responsive desde 360 px; foco visible; aria-labels; contraste AA. Meta Lighthouse ≥ 90 en Accesibilidad y Buenas prácticas. |
| UI-RNF-05 | DNI enmascarado en listados (formato `7***567`). |
| UI-RNF-06 | Cobertura de tests unitarios ≥ 70% de líneas globales, ≥ 80% en `core/`. Reporte lcov. |

### [mpi](../services/mpi/SPEC.md)

| ID del SPEC | Requisito |
|---|---|
| MPI-RF-01 | Registrar o actualizar la vinculación de un DNI con un establecimiento (idempotente por `dni + establecimiento`). |
| MPI-RF-02 | Buscar por DNI y devolver la lista de establecimientos con historial, ordenada por `ultima_atencion` descendente. |
| MPI-RF-03 | Validar que el DNI tenga exactamente 8 dígitos; si no, responder 400. |
| MPI-RF-04 | Rechazar vinculaciones a establecimientos inexistentes o inactivos (422). |
| MPI-RF-05 | Cachear el resultado de la búsqueda en Redis por 10 minutos e invalidarlo al registrar una vinculación de ese DNI. |
| MPI-RF-06 | Las búsquedas leen de la réplica de lectura; las escrituras van al primario. |
| MPI-RF-07 | Los simuladores de posta y clínica registran automáticamente el vínculo en el MPI al recibir `POST /atenciones`. Usan client credentials (cliente `sim-mpi-client`, rol `SERVICIO`) para autenticarse contra el Gateway antes de llamar a `PUT /api/v1/mpi/vinculos`. |
| MPI-RNF-01 | Búsqueda por DNI: p95 < 200 ms con caché y < 500 ms sin caché, con 500 usuarios concurrentes. |
| MPI-RNF-02 | El servicio es *stateless* y debe poder ejecutarse en N réplicas. |
| MPI-RNF-03 | Nunca escribir el DNI completo en logs (enmascarar: `7***567`). |
| MPI-RNF-04 | Exponer contadores Micrometer `mpi.cache.hit` y `mpi.cache.miss` en `/actuator/prometheus` y `/actuator/metrics`. |
| MPI-RNF-05 | Si Redis falla (lectura o escritura): registrar WARN y continuar contra PostgreSQL. Nunca devolver 500 por fallo de caché. |

### [consent](../services/consent/SPEC.md)

| ID del SPEC | Requisito |
|---|---|
| CONS-RF-01 | Consultar consentimiento por DNI (`GET /pacientes/{dni}`). Devuelve 404 si no existe. |
| CONS-RF-02 | Registrar consentimiento (`PUT /pacientes/{dni}`). Devuelve 201 si es nuevo, 200 si actualiza. |
| CONS-RF-03 | El DNI en el path se valida: exactamente 8 dígitos; si no, 400 con ProblemDetail. |
| CONS-RF-04 | El estado en el body acepta solo `GRANTED` o `REVOKED`; si no, 400 con ProblemDetail. |
| CONS-RF-05 | El DNI nunca se almacena en claro: se persiste el HMAC-SHA256(DNI, pepper). |
| CONS-RF-06 | El portal exige confirmación explícita (diálogo modal) antes de ejecutar una revocación (estado `REVOKED`). El diálogo muestra el DNI enmascarado y una advertencia de impacto. |
| CONS-RNF-01 | Seudonimización HMAC-SHA256: `DniHasher` usa `app.consent.dni-pepper` (env `CONSENT_DNI_PEPPER`). SHA-256 sin clave es reversible por fuerza bruta en 10^8 DNIs; HMAC elimina ese vector. p95 < 100ms con índice sobre `dni_hash`. Validado por test: mismo DNI → mismo hash; hash ≠ SHA-256 puro. |
| CONS-RNF-02 | Cachear consultas de consentimiento en Redis por HMAC del DNI, TTL 60 s. Invalidar entrada al registrar o actualizar (`PUT`). Si Redis falla: WARN y continuar contra PostgreSQL, nunca 500. |

### [audit](../services/audit/SPEC.md)

| ID del SPEC | Requisito |
|---|---|
| AUD-RF-01 | Registrar un evento de acceso (`POST /accesos`). Devuelve 201. Solo roles MEDICO, ADMIN_ESTABLECIMIENTO, ADMIN_PLATAFORMA. El campo `usuario` se toma del JWT (`preferred_username`); el campo `usuario` del body es ignorado. |
| AUD-RF-02 | El campo `dniMasked` debe cumplir el formato enmascarado (`\\d{1}\\*{3}\\d{3}`). |
| AUD-RF-03 | Los campos `renipressConsultado` y `operacion` son obligatorios; si faltan, 400 con ProblemDetail. |
| AUD-RF-04 | Cada registro es inmutable (`creado_en` se asigna en `@PrePersist`, no actualizable). |
| AUD-RF-05 | Los registros de auditoría son inmutables a nivel DB: un trigger `BEFORE UPDATE OR DELETE` en `audit.acceso` rechaza cualquier modificación posterior al INSERT. |
| AUD-RF-06 | El paciente puede consultar sus propios accesos vía `GET /mis-accesos` (rol `PACIENTE`). El endpoint extrae el DNI del claim `dni` del JWT, computa `HMAC-SHA256(dni, pepper)` y filtra por la columna `dni_hmac` (V5__add_dni_hmac.sql). El gateway registra el HMAC en cada `POST /accesos`. |
| AUD-RNF-01 | El gateway llama al audit con fire-and-forget: un fallo del servicio no bloquea la respuesta al usuario. |
| AUD-RNF-02 | La tabla `audit.acceso` está particionada por rango mensual de `creado_en` (DEFAULT + 6 meses). La PK incluye `creado_en` para garantizar el partition pruning. Los registros de diferentes meses van a diferentes particiones. |

### [gateway](../services/gateway/SPEC.md)

| ID del SPEC | Requisito |
|---|---|
| GW-RF-01 | `GET /api/v1/pacientes/{dni}/historia` devuelve la historia agregada. |
| GW-RF-02 | Si el paciente no tiene consentimiento registrado (404 del servicio consent) o su estado es REVOKED, devuelve 403. Si el servicio consent no está disponible (5xx/timeout), devuelve 503 (fail-closed). |
| GW-RF-03 | DNI debe tener exactamente 8 dígitos; si no, 400 con ProblemDetail. |
| GW-RF-04 | Las llamadas a los adaptadores FHIR se ejecutan en paralelo. |
| GW-RF-05 | Si un adaptador FHIR falla, el establecimiento aparece con `disponible=false` (soft circuit break). |
| GW-RF-06 | El DNI nunca se registra en logs: solo la forma enmascarada. |
| GW-RF-07 | Cada acceso queda registrado en el servicio Audit (fire-and-forget), incluyendo accesos denegados. |
| GW-RF-08 | Solo usuarios con roles MEDICO, ADMIN_ESTABLECIMIENTO o ADMIN_PLATAFORMA pueden consultar historias; AUDITOR → 403. |
| GW-RF-09 | `GET/PUT /api/v1/mpi/**` · Servicio MPI · MEDICO, ADMIN_EST, ADMIN_PLATAFORMA (escritura: + SERVICIO) |
| GW-RF-10 | `GET/PUT /api/v1/consent/**` · Servicio Consent · Lectura: auth; Escritura: MEDICO, ADMIN_EST, ADMIN_PLATAFORMA |
| GW-RF-11 | `GET /api/v1/audit/accesos` · Servicio Audit · AUDITOR, ADMIN_PLATAFORMA |
| GW-RF-11 | `GET /api/v1/audit/estadisticas` · Servicio Audit · Cualquier auth |
| GW-RF-12 | `GET /api/v1/audit/mis-accesos` · Servicio Audit · PACIENTE, ADMIN_PLATAFORMA |
| GW-RNF-01 | Tiempo de respuesta p95 < 2000ms con todos los adaptadores disponibles (200 VUs). |
| GW-RNF-02 | El fallo del servicio Audit no bloquea la respuesta al usuario (fire-and-forget). El fallo del servicio Consent retorna 503 (fail-closed: datos de salud requieren consentimiento verificable). |
| GW-RNF-03 | Virtual threads habilitados (`spring.threads.virtual.enabled=true`). |
| GW-RNF-04 | Timeout de conexión a servicios downstream: 2 s (hardcoded). |
| GW-RNF-05 | Timeout de respuesta a servicios downstream: configurable via `app.http.timeout-ms` (default 5 s). |
