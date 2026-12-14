# SPEC — Portal Angular PNI-HCE

- **Versión:** 0.1 · **Estado:** Activo
- **Framework:** Angular 22 + PrimeNG 22
- **Puerto (dev):** 4200 · **Proxy:** todo `/api/v1/**` → Gateway (puerto 8080)

## 1. Propósito
Interfaz web para profesionales de salud, administradores, auditores y pacientes.
El portal interactúa **exclusivamente** con el Gateway; nunca llama directamente a MPI, Consent o Audit.

## 2. Requisitos funcionales

| ID | Descripción |
|---|---|
| UI-RF-01 | Autenticación OIDC con Keycloak (PKCE S256). El token se renueva automáticamente. |
| UI-RF-02 | Buscar paciente por DNI y ver en qué establecimientos tiene historial (rol MEDICO/ADMIN_EST/ADMIN_PLATAFORMA). |
| UI-RF-03 | Ver historia clínica agregada con secciones FHIR (Patient, Condition, AllergyIntolerance, MedicationStatement, Encounter, Observation) por establecimiento. JSON FHIR crudo en panel colapsable. |
| UI-RF-04 | Gestionar consentimiento: otorgar o revocar. Revocar requiere confirmación explícita. |
| UI-RF-05 | Rol PACIENTE: ver listado de accesos propios (`GET /api/v1/audit/mis-accesos`). Muestra el usuario que realizó cada consulta y enmascara el DNI. |
| UI-RF-06 | Auditoría paginada con filtros de fecha/operación/resultado (rol AUDITOR/ADMIN_PLATAFORMA). |
| UI-RF-07 | Dashboard con estadísticas: establecimientos activos, pacientes indexados, accesos hoy. |

## 3. Requisitos no funcionales

| ID | Descripción |
|---|---|
| UI-RNF-01 | Componente reutilizable `estado-vista`: loading (skeleton), vacío, error con reintentar, sin permisos. Se usa en todas las vistas. |
| UI-RNF-02 | Badge de firma (válida/inválida/sin firma) con tooltip: firmante, CMP, vigencia del certificado. |
| UI-RNF-03 | Establecimiento sin respuesta FHIR: tarjeta "No disponible" sin romper la vista. |
| UI-RNF-04 | Responsive desde 360 px; foco visible; aria-labels; contraste AA. Meta Lighthouse ≥ 90 en Accesibilidad y Buenas prácticas. |
| UI-RNF-05 | DNI enmascarado en listados (formato `7***567`). |
| UI-RNF-06 | Cobertura de tests unitarios ≥ 70% de líneas globales, ≥ 80% en `core/`. Reporte lcov. |

## 4. Rutas

| Ruta | Componente | Roles |
|---|---|---|
| `/dashboard` | DashboardComponent | auth |
| `/buscar` | BuscarPacienteComponent | MEDICO, ADMIN_EST, ADMIN_PLATAFORMA |
| `/historia/:dni` | HistoriaPacienteComponent | MEDICO, ADMIN_EST, ADMIN_PLATAFORMA |
| `/consentimiento` | RegistrarConsentimientoComponent | MEDICO, ADMIN_EST, ADMIN_PLATAFORMA |
| `/auditoria` | AuditoriaComponent | AUDITOR, ADMIN_PLATAFORMA |
| `/mis-accesos` | MisAccesosComponent | PACIENTE, ADMIN_PLATAFORMA |
| `/sin-acceso` | SinAccesoComponent | libre |
