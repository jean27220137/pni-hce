# ADR-0011: Autenticación centralizada con Keycloak y RBAC

- **Estado:** Aceptado
- **Fecha:** 2026-11-30

## Contexto

PNI-HCE debe cumplir dos obligaciones regulatorias:

1. **Ley 29733 (datos personales)**: cada acceso debe ser trazable a un usuario identificado.
2. **Ley 30024 (HCE)**: solo profesionales de salud habilitados pueden registrar o consultar historia clínica.

Además, la rúbrica académica exige demostrar control de acceso por rol y gestión de usuarios con validación de identidad.

Hasta este sprint el sistema era abierto: cualquier llamada al Gateway accedía a todo. Hace falta un **identity provider (IdP)** profesional, no un auth casero.

## Decisión

Adoptar **Keycloak** como IdP centralizado, operando bajo el estándar **OpenID Connect + OAuth 2.0 + JWT**. Cada microservicio se configura como *OAuth2 Resource Server* y valida el JWT firmado por Keycloak.

### Topología

```
┌────────────┐  (1) login       ┌──────────────┐
│ Frontend   │─────────────────▶│  Keycloak    │
│ (Angular)  │  (2) tokens  JWT │  (realm      │
│            │◀─────────────────│   pni-hce)   │
└──────┬─────┘                  └──────────────┘
       │                               ▲
       │ (3) requests con              │
       │     Bearer JWT                │ (4) validación
       ▼                               │     JWKS
┌──────────────────────────────────────┴──────┐
│          Gateway + microservicios            │
│     (OAuth2 Resource Server + @PreAuthorize) │
└──────────────────────────────────────────────┘
```

### Roles definidos

| Rol | Puede | No puede |
|---|---|---|
| `MEDICO` | Buscar paciente, ver historia federada, registrar vínculo, registrar consentimiento | Ver auditoría global, administrar usuarios |
| `ADMIN_ESTABLECIMIENTO` | Gestionar sus médicos, ver estadísticas de SU establecimiento | Gestionar otros establecimientos |
| `AUDITOR` | Ver y exportar auditoría completa | Modificar datos, acceder a HCE |
| `ADMIN_PLATAFORMA` | Todo | — |
| *(no autenticado)* | *Nada: todos los endpoints requieren JWT válido* | — |

### Validación de identidad al registrar usuario

Antes de crear un usuario en Keycloak, el `UsuarioService` valida:

1. **DNI contra RENIEC** (mock en prototipo, API real en producción) → devuelve nombre completo.
2. Si el rol es `MEDICO`: **CMP contra Colegio Médico del Perú** → confirma colegiatura activa.

Si ambas validaciones pasan, se crea el usuario en Keycloak via *Admin API* y en la tabla local `usuario`.

## Alternativas descartadas

- **Spring Security + JWT in-house**: más rápido de implementar pero requiere construir UI de gestión de usuarios, recuperación de contraseña, MFA, etc. desde cero. Keycloak lo trae listo.
- **OAuth2 de Google/Microsoft**: viola el principio de cuentas controladas por la institución (un médico usa correo personal → trazabilidad débil).
- **Mock con selector de rol**: insuficiente para un sistema de salud; imposible defender en el informe.
- **Auth0 / Okta cloud**: dependencia de terceros, costo recurrente, pérdida de soberanía de identidades.

## Consecuencias

### Positivas
- (+) Estándar OIDC/OAuth2 ampliamente auditado.
- (+) UI de administración de usuarios **integrada** (no hay que construirla).
- (+) MFA, bloqueo por intentos fallidos, políticas de contraseña → gratis.
- (+) Se puede federar con AD/LDAP de hospitales reales en producción sin cambio de código.
- (+) Cada log del Audit queda ligado a un `preferred_username` → trazabilidad legal cumplida.

### Negativas
- (−) Keycloak suma ~300 MB de RAM al stack local.
- (−) Curva de aprendizaje del realm/clients inicial (~2-3 h).

### Mitigaciones
- Realm exportado como JSON (`infra/keycloak/realm-pni-hce.json`) e importado automáticamente al levantar el contenedor → reproducible en cualquier máquina.
- En producción Azure: Container App dedicado para Keycloak con Postgres propio, HTTPS vía gateway.

## Trazabilidad

- Requisitos: `AUTH-RF-01..05` (se agregan al SPEC global).
- Código: `infra/keycloak/`, `services/*/security/`, `frontend/src/app/core/auth/`.
- Tests: `SecurityConfigIT` por servicio (403 sin rol, 200 con rol correcto).
