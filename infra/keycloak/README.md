# Keycloak — identity provider del prototipo

## Qué levanta

Un contenedor Keycloak 26 en modo *dev* con el realm `pni-hce` importado
automáticamente (`realm-pni-hce.json`).

- Admin console: http://localhost:8180 (usuario `admin` / contraseña `admin_dev`)
- Issuer OIDC: `http://localhost:8180/realms/pni-hce`
- JWKS endpoint: `http://localhost:8180/realms/pni-hce/protocol/openid-connect/certs`

## Usuarios de prueba

| Usuario | Contraseña | Rol | Establecimiento |
|---|---|---|---|
| `dr.perez` | `medico123` | MEDICO | POSTA0001 |
| `dra.torres` | `medico123` | MEDICO | CLINI0001 |
| `admin.posta` | `admin123` | ADMIN_ESTABLECIMIENTO | POSTA0001 |
| `auditor` | `auditor123` | AUDITOR | — |
| `admin` | `admin123` | ADMIN_PLATAFORMA | — |

## Cliente SPA (frontend Angular)

- `clientId`: `pnihce-portal`
- Flujo: **Authorization Code + PKCE** (standard para SPAs)
- Redirect URIs: `http://localhost:4200/*` y `https://pnihce.xyz/*`

## Cliente admin API (uso server-side)

- `clientId`: `pnihce-admin-api`
- Secret: `admin-api-secret-dev`
- Usado por el servicio de registro para crear usuarios vía Admin REST.

## Claims custom del token

Además de los claims estándar OIDC, cada token incluye:

- `dni`: DNI del usuario
- `cmp`: número de colegiatura (solo médicos)
- `establecimiento`: código RENIPRESS al que pertenece
- `realm_access.roles`: lista de roles

Estos claims son extraídos por cada microservicio para RBAC y auditoría.

## Comandos útiles

```bash
# Levantar solo Keycloak
docker compose -f infra/docker-compose.dev.yml up -d keycloak

# Ver logs
docker logs -f pni-hce-dev-keycloak-1

# Obtener token (útil para probar con curl/Postman)
curl -X POST http://localhost:8180/realms/pni-hce/protocol/openid-connect/token \
  -d "client_id=pnihce-portal" \
  -d "username=dr.perez" \
  -d "password=medico123" \
  -d "grant_type=password" \
  -d "scope=openid"
```

## Producción (Azure)

En Azure se despliega Keycloak como Container App con:
- Base de datos PostgreSQL managed (no in-memory).
- Hostname custom `auth.pnihce.xyz`.
- `KC_PROXY=edge` para respetar Cloudflare upstream.
