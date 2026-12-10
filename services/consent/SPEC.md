# SPEC — Servicio Consent (Gestión de Consentimiento)

- **Versión:** 0.1 · **Estado:** Borrador
- **Paquete:** `pe.edu.unsch.pnihce.consent`
- **Puerto (dev):** 8083 · **Ruta en gateway:** `/api/v1/consent/**`

## 1. Propósito
Registrar y consultar el consentimiento del paciente para que sus datos clínicos sean accedidos a través de la plataforma. Aplica Ley 29733 (Protección de Datos Personales): el DNI nunca se almacena en claro; se usa el hash SHA-256.

## 2. Modelo de datos

### `consentimiento`
| Campo | Tipo | Nota |
|---|---|---|
| `id` | UUID PK | |
| `dni_hash` | CHAR(64) UNIQUE | SHA-256 del DNI |
| `estado` | VARCHAR(10) | `GRANTED` o `REVOKED` |
| `establecimiento_origen` | VARCHAR(20) | Establecimiento que registró el consentimiento |
| `observacion` | TEXT | Texto libre opcional |
| `creado_en` | TIMESTAMPTZ | Inmutable |
| `actualizado_en` | TIMESTAMPTZ | Actualiza en cada PUT |

## 3. Requisitos funcionales

| ID | Descripción |
|---|---|
| CONS-RF-01 | Consultar consentimiento por DNI (`GET /pacientes/{dni}`). Devuelve 404 si no existe. |
| CONS-RF-02 | Registrar consentimiento (`PUT /pacientes/{dni}`). Devuelve 201 si es nuevo, 200 si actualiza. |
| CONS-RF-03 | El DNI en el path se valida: exactamente 8 dígitos; si no, 400 con ProblemDetail. |
| CONS-RF-04 | El estado en el body acepta solo `GRANTED` o `REVOKED`; si no, 400 con ProblemDetail. |
| CONS-RF-05 | El DNI nunca se almacena en claro: se persiste el HMAC-SHA256(DNI, pepper). |
| CONS-RF-06 | El portal exige confirmación explícita (diálogo modal) antes de ejecutar una revocación (estado `REVOKED`). El diálogo muestra el DNI enmascarado y una advertencia de impacto. |

## 4. Requisitos no funcionales

| ID | Descripción |
|---|---|
| CONS-RNF-01 | Seudonimización HMAC-SHA256: `DniHasher` usa `app.consent.dni-pepper` (env `CONSENT_DNI_PEPPER`). SHA-256 sin clave es reversible por fuerza bruta en 10^8 DNIs; HMAC elimina ese vector. p95 < 100ms con índice sobre `dni_hash`. Validado por test: mismo DNI → mismo hash; hash ≠ SHA-256 puro. |
| CONS-RNF-02 | Cachear consultas de consentimiento en Redis por HMAC del DNI, TTL 60 s. Invalidar entrada al registrar o actualizar (`PUT`). Si Redis falla: WARN y continuar contra PostgreSQL, nunca 500. **[JUnit: `ConsentControllerIntegrationTest#consultar_segundaVez_devuelveFuenteCache` / `consultar_redisFalla_devuelveDesdeDb`]** |
