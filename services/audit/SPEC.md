# SPEC — Servicio Audit (Registro de Accesos)

- **Versión:** 0.1 · **Estado:** Borrador
- **Paquete:** `pe.edu.unsch.pnihce.audit`
- **Puerto (dev):** 8082 · **Ruta en gateway:** `/api/v1/audit/**`

## 1. Propósito
Registrar cada intento de acceso a una historia clínica para cumplir con el trazabilidad requerida por Ley 29733. El DNI nunca se registra en claro: solo la versión enmascarada (`7***567`).

## 2. Modelo de datos

### `acceso`
| Campo | Tipo | Nota |
|---|---|---|
| `id` | UUID PK | |
| `dni_masked` | VARCHAR(10) NOT NULL | DNI enmascarado (nunca en claro) |
| `establecimiento_origen` | VARCHAR(20) | Establecimiento que inició la consulta |
| `renipress_consultado` | VARCHAR(20) NOT NULL | Establecimiento cuya HCE fue consultada |
| `operacion` | VARCHAR(30) NOT NULL | Ej: `CONSULTA_HISTORIA` |
| `exitoso` | BOOLEAN NOT NULL | Si la consulta al adaptador FHIR fue exitosa |
| `detalle` | TEXT | Información adicional opcional |
| `creado_en` | TIMESTAMPTZ NOT NULL | Inmutable |

## 3. Requisitos funcionales

| ID | Descripción |
|---|---|
| AUD-RF-01 | Registrar un evento de acceso (`POST /accesos`). Devuelve 201. Solo roles MEDICO, ADMIN_ESTABLECIMIENTO, ADMIN_PLATAFORMA. El campo `usuario` se toma del JWT (`preferred_username`); el campo `usuario` del body es ignorado. |
| AUD-RF-02 | El campo `dniMasked` debe cumplir el formato enmascarado (`\\d{1}\\*{3}\\d{3}`). |
| AUD-RF-03 | Los campos `renipressConsultado` y `operacion` son obligatorios; si faltan, 400 con ProblemDetail. |
| AUD-RF-04 | Cada registro es inmutable (`creado_en` se asigna en `@PrePersist`, no actualizable). |
| AUD-RF-05 | Los registros de auditoría son inmutables a nivel DB: un trigger `BEFORE UPDATE OR DELETE` en `audit.acceso` rechaza cualquier modificación posterior al INSERT. |
| AUD-RF-06 | El paciente puede consultar sus propios accesos vía `GET /mis-accesos` (rol `PACIENTE`). El endpoint extrae el DNI del claim `dni` del JWT, computa `HMAC-SHA256(dni, pepper)` y filtra por la columna `dni_hmac` (V5__add_dni_hmac.sql). El gateway registra el HMAC en cada `POST /accesos`. |
| AUD-RF-07 | `GET /estadisticas`: el recuento de accesos del día (`accesosHoy`) se calcula con medianoche en la zona `America/Lima` (UTC-5). El servidor Docker corre en UTC; sin esta corrección la ventana horaria desplaza ≈5 h. **[Test: `estadisticas_hoy_contaRegistrosDeHoyLima`]** |
| AUD-RF-08 | `GET /estadisticas/por-usuario`: devuelve lista `[{usuario, consultasHoy}]` agrupada por `usuario`, con la misma zona horaria Lima de AUD-RF-07. Roles: `AUDITOR`, `ADMIN_PLATAFORMA`, `ADMIN_ESTABLECIMIENTO`. El filtro por `establecimientoOrigen` se acepta como `?establecimiento=` para que el gateway aplique RBAC de sede. **[Test: `estadisticasPorUsuario_devuelveAgregado`, `estadisticasPorUsuario_filtroEstablecimiento`]** |

## 4. Requisitos no funcionales

| ID | Descripción |
|---|---|
| AUD-RNF-01 | El gateway llama al audit con fire-and-forget: un fallo del servicio no bloquea la respuesta al usuario. |
| AUD-RNF-02 | La tabla `audit.acceso` está particionada por rango mensual de `creado_en` (DEFAULT + 6 meses). La PK incluye `creado_en` para garantizar el partition pruning. Los registros de diferentes meses van a diferentes particiones. **[JUnit: `AuditControllerIntegrationTest#acceso_particionPorMes_diferentesParticiones`]** |
