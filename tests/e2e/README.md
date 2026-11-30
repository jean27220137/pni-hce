# Pruebas E2E — Playwright

Cobertura E2E del portal PNI-HCE con tres roles del sistema.

## Estructura

| Archivo | Rol | Qué prueba |
|---|---|---|
| `tests/auth.setup.ts` | — | Login OIDC contra Keycloak y guarda storageState por rol |
| `tests/buscar-paciente.medico.spec.ts` | MEDICO | Formulario, validación DNI, fuente db vs caché |
| `tests/historia-federada.medico.spec.ts` | MEDICO | Historia unificada con firma JWS verificada |
| `tests/rbac.medico.spec.ts` | MEDICO | Menú filtrado, no acceso a `/auditoria` |
| `tests/auditoria.auditor.spec.ts` | AUDITOR | Tabla, filtros, export CSV |
| `tests/rbac.auditor.spec.ts` | AUDITOR | Menú filtrado, no acceso a `/buscar` |
| `tests/dashboard.admin.spec.ts` | ADMIN_PLATAFORMA | 4 KPIs + dark mode toggle |

## Prerrequisitos para correrlos

El stack completo debe estar arriba:

```bash
# 1. Infra (containers)
docker compose -f infra/docker-compose.dev.yml up -d postgres redis keycloak

# 2. Simuladores (en terminales separadas o IntelliJ)
java -jar simulators/reniec/target/simulator-reniec-0.0.1-SNAPSHOT.jar
java -jar simulators/cmp/target/simulator-cmp-0.0.1-SNAPSHOT.jar
java -jar simulators/posta/target/simulator-posta-0.0.1-SNAPSHOT.jar \
  --firma.medico.key="$PWD/infra/pki/out/medico_cmp_12345.key.pem" \
  --firma.medico.cert="$PWD/infra/pki/out/medico_cmp_12345.cert.pem"
java -jar simulators/clinica/target/simulator-clinica-0.0.1-SNAPSHOT.jar \
  --firma.medico.key="$PWD/infra/pki/out/medico_cmp_67890.key.pem" \
  --firma.medico.cert="$PWD/infra/pki/out/medico_cmp_67890.cert.pem"

# 3. Microservicios (IntelliJ o CLI)
java -jar services/mpi/target/mpi-0.0.1-SNAPSHOT.jar      --spring.profiles.active=dev
java -jar services/audit/target/audit-0.0.1-SNAPSHOT.jar  --spring.profiles.active=dev
java -jar services/consent/target/consent-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev
java -jar services/gateway/target/gateway-0.0.1-SNAPSHOT.jar \
  --firma.ca-pem="$PWD/infra/pki/out/ca.cert.pem"

# 4. Frontend
cd frontend && npm start
```

## Ejecución

```bash
cd tests/e2e
npm install
npx playwright install chromium

# Corre todos los proyectos (setup + medico + auditor + admin)
npx playwright test

# Solo un rol:
npx playwright test --project=medico

# Con UI interactiva:
npx playwright test --ui

# Ver reporte HTML tras la corrida:
npx playwright show-report
```

## Patrón: storageState por rol

El proyecto `setup` ejecuta `auth.setup.ts`, que hace **login UI real contra
Keycloak** con cada uno de los 3 usuarios (dr.perez, auditor, admin) y guarda
el estado en `.auth/{rol}.json`.

Los proyectos `medico`, `auditor`, `admin` **dependen** de `setup` y arrancan
cada test ya autenticados, sin volver a navegar la pantalla de login
(Playwright: https://playwright.dev/docs/auth).

## Notas

- Los tests NO corren en paralelo (`fullyParallel: false`) porque comparten
  BD/Redis con los microservicios y podrían pisarse.
- Se genera reporte HTML en `playwright-report/`.
- Los artefactos (screenshots, video, trace) solo se capturan si el test falla.
- `.auth/` está en `.gitignore` — los storageState se regeneran en cada corrida.
