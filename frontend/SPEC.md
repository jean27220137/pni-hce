# SPEC — Portal Angular PNI-HCE

- **Versión:** 0.1 · **Estado:** Activo
- **Framework:** Angular 21 + PrimeNG 21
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
| UI-RF-08 | Gestión de usuarios (`/usuarios`): tabla con buscador, filtros por rol y establecimiento, paginación, columnas nombre/usuario/rol/establecimiento/CMP/estado, acciones ver/resetear contraseña. Guard: `ADMIN_ESTABLECIMIENTO`, `ADMIN_PLATAFORMA`. |
| UI-RF-09 | Registrar médico: diálogo de 2 pasos. Paso 1: DNI → autocompleta nombres desde RENIEC; CMP → valida en CMP. Paso 2: usuario/email/rol/establecimiento. Al crear, mostrar contraseña temporal una sola vez con botón copiar. |
| UI-RF-10 | Buscador global de DNI en la topbar (8 dígitos, Enter → `/historia/:dni`). Visible solo para roles MEDICO/ADMIN_EST/ADMIN_PLATAFORMA. Desplegable con los últimos 5 pacientes consultados (localStorage, DNI enmascarado). |
| UI-RF-11 | Historia clínica con cabecera sticky (nombre, edad, sexo, DNI enmascarado, chips de establecimientos, alergias como chips rojos o "Sin alergias conocidas") y navegación por `p-tabs`: Resumen / Atenciones / Laboratorio y signos / Medicación / Vacunas y procedimientos / FHIR. Establecimientos no disponibles como aviso inline, no como error de página. |
| UI-RF-12 | Dashboard diferenciado por rol: MEDICO (accesos directos + últimos pacientes consultados desde localStorage); ADMIN_EST/ADMIN_PLATAFORMA (tarjetas de establecimientos con estado en línea); AUDITOR/ADMIN_PLATAFORMA (panel de métricas de accesos con valores al día). |
| UI-RF-13 | `NotificacionService` centralizado: wraps `MessageService` de PrimeNG, mapea `HttpErrorResponse` con códigos 400–503 a mensajes en español. Botones de acción con `[loading]` durante envío. Confirmación en revocar consentimiento. |

## 3. Requisitos no funcionales

| ID | Descripción |
|---|---|
| UI-RNF-01 | Componente reutilizable `estado-vista`: loading (skeleton), vacío, error con reintentar, sin permisos. Se usa en todas las vistas. |
| UI-RNF-02 | Badge de firma (válida/inválida/sin firma) con tooltip: firmante, CMP, vigencia del certificado. |
| UI-RNF-03 | Establecimiento sin respuesta FHIR: tarjeta "No disponible" sin romper la vista. |
| UI-RNF-04 | Responsive desde 360 px; foco visible; aria-labels; contraste AA. Meta Lighthouse ≥ 90 en Accesibilidad y Buenas prácticas. |
| UI-RNF-05 | DNI enmascarado en listados (formato `7***567`). |
| UI-RNF-06 | Cobertura de tests unitarios ≥ 70% de líneas globales, ≥ 80% en `core/`. Reporte lcov. |
| UI-RNF-07 | Layout tipo aplicación clínica: sidebar izquierdo colapsable (220 px expandido / 60 px colapsado). En móvil (< 768 px) el sidebar se reemplaza por menú hamburguesa con overlay. Topbar: nombre, rol y establecimiento del usuario, botón cerrar sesión, breadcrumbs. |
| UI-RNF-08 | Tema coherente: color primario institucional azul salud (`--pni-primary: #1a56db`), tipografía system-ui, tarjetas con sombra, tablas zebra. Tokens CSS centralizados en `styles.scss`. |
| UI-RNF-09 | Tema de login de Keycloak personalizado (`infra/keycloak/themes/pnihce/login`): extiende `keycloak.v2`, aplica logo y colores PNI-HCE, textos en español. Configurado en `realm-pni-hce.json` con `loginTheme: "pnihce"`. |
| UI-RNF-10 | Accesibilidad AA: `aria-label` en todos los botones de solo ícono, `focus-visible` con outline visible, contraste mínimo 4.5:1 en texto normal. Responsive hasta 360 px. |

## 4. Rutas

| Ruta | Componente | Roles |
|---|---|---|
| `/dashboard` | DashboardComponent | auth |
| `/buscar` | BuscarPacienteComponent | MEDICO, ADMIN_EST, ADMIN_PLATAFORMA |
| `/historia/:dni` | HistoriaPacienteComponent | MEDICO, ADMIN_EST, ADMIN_PLATAFORMA |
| `/consentimiento` | RegistrarConsentimientoComponent | MEDICO, ADMIN_EST, ADMIN_PLATAFORMA |
| `/auditoria` | AuditoriaComponent | AUDITOR, ADMIN_PLATAFORMA |
| `/mis-accesos` | MisAccesosComponent | PACIENTE, ADMIN_PLATAFORMA |
| `/usuarios` | UsuariosComponent | ADMIN_ESTABLECIMIENTO, ADMIN_PLATAFORMA |
| `/sin-acceso` | SinAccesoComponent | libre |
