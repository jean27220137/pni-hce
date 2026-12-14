# PNI-HCE

**Arquitectura de Software de Alta Concurrencia para la Interoperabilidad de Historias Clínicas Electrónicas**
Piloto: región Ayacucho · IS-488 Arquitectura de Software · UNSCH 2026-2

Plataforma que permite que dos establecimientos de salud distintos (una posta del MINSA y una clínica privada) intercambien historias clínicas electrónicas en tiempo real mediante HL7 FHIR R4, sin centralizar los datos (modelo federado).

---

[![CI](https://github.com/jean27220137/pni-hce/actions/workflows/ci.yml/badge.svg)](https://github.com/jean27220137/pni-hce/actions/workflows/ci.yml)

| URL | Descripción |
|---|---|
| **[pnihce.online](https://pnihce.online)** | Portal principal · zona en propagación (DNS carol/kaiser.ns.cloudflare.com) |
| **[api.pnihce.online](https://api.pnihce.online/actuator/health)** | Gateway REST · `/actuator/health` |
| **[auth.pnihce.online](https://auth.pnihce.online/realms/pni-hce/.well-known/openid-configuration)** | Keycloak OIDC |
| [pni-hce.jean-ramos-27.workers.dev](https://pni-hce.jean-ramos-27.workers.dev) | Fallback workers.dev (siempre disponible) |

![Contenedores del piloto y dependencias clínicas](docs/diagramas/contenedores.svg)

[Fuente editable del diagrama](docs/diagramas/contenedores.puml)

## Cómo evaluar este proyecto

1. Elegir un RF o RNF en [requerimientos](docs/requerimientos.md) y abrir el SPEC correspondiente. Usar el [índice de evidencias](docs/evidencias/README.md) para distinguir los artefactos disponibles de las mediciones pendientes.
2. Revisar los [modelos y secuencias](docs/analisis-diseno.md) y seguir la consulta de un paciente sintético desde el portal hasta los adaptadores. Contrastar el resultado con el registro de auditoría.
3. En el entorno de prueba, comparar consentimiento otorgado y revocado, una sede disponible y otra caída y la consulta del paciente con la del auditor. Registrar fecha, entorno y commit.
4. Revisar el build y los tests del mismo commit. Para rendimiento, contrastar carga realmente alcanzada, p95 y errores con los RNF y completar las evidencias de infraestructura.

| Documentación | Qué permite comprobar |
|---|---|
| [Requerimientos](docs/requerimientos.md) | Actores, criterios de aceptación y catálogo de los cinco SPEC |
| [Análisis y diseño](docs/analisis-diseno.md) | Casos de uso, dominio, ER y secuencias |
| [Arquitectura](docs/arquitectura.md) | C4, Azure, CI/CD y 13 ADR |
| [Cloudflare](docs/infra/cloudflare.md) | Subdominio gratuito, HTTPS y evidencias del CDN |
| [Escalabilidad](docs/escalabilidad.md) | Mecanismos, metas y plantilla para k6 |
| [Evidencias](docs/evidencias/README.md) | Índice de evaluación y rutas de entrega |
| [Guion de demo](docs/demo/guion.md) | Cuentas locales, casos de prueba y pasos para el ensayo |
| [SDD](docs/metodologia/sdd.md) y [Scrum](docs/metodologia/scrum.md) | Metodología y sprints |

## Inicio rápido — desarrollo local

Para preparar los certificados de prueba que necesitan los adaptadores, consultar la [guía de PKI](infra/pki/README.md).

### Requisitos previos

| Herramienta | Versión mínima |
|---|---|
| Docker Desktop | 4.x (con compose plugin) |
| Java (JDK) | 21 |
| Node.js | 22 LTS |
| Maven | 3.9+ (o usar `./mvnw` incluido en services/mpi) |
| IDE | IntelliJ IDEA 2024.1+ **o** VS Code con extensiones Java |

---

### Paso 1 — Levantar la infraestructura con Docker

```bash
docker compose -f infra/docker-compose.dev.yml up -d postgres redis keycloak posta-adapter clinica-adapter
```

Esto inicia:
- **PostgreSQL 16** en `localhost:5432` — bases `mpi_db`, `audit_db` y `consent_db` inicializadas desde `infra/postgres/init-dev/`; Flyway aplica los esquemas por servicio
- **Redis 7** en `localhost:6379` — caché para el MPI
- **posta-adapter** en `localhost:8091` — simulador FHIR de la Posta de Salud San Juan Bautista
- **clinica-adapter** en `localhost:8092` — simulador FHIR de la Clínica Santa María

Verificar que todo está sano:
```bash
docker compose -f infra/docker-compose.dev.yml ps
```

**Datos de prueba precargados** (disponibles sin ninguna acción extra):

| DNI | Establecimientos | Consentimiento |
|---|---|---|
| `71234567` | Posta `POSTA-HC-000981` + Clínica `CLINI-HC-000101` | GRANTED |
| `45678901` | Posta `POSTA-HC-000982` | GRANTED |
| `48900123` | Clínica `CLINI-HC-000102` | GRANTED |

---

### Paso 2 — Abrir el proyecto en el IDE

#### IntelliJ IDEA

1. `File → Open` → seleccionar **`pom.xml` en la raíz del repositorio**.
2. IntelliJ importará los módulos del POM raíz, incluidos `commons/privacidad`, `mpi`, `audit`, `consent` y `gateway`.
3. Las configuraciones de ejecución aparecerán en el menú desplegable:

```
0 — Docker Infra (postgres+redis+simulators)   ← docker compose desde el IDE (opcional)
1 — MPI :8081
2 — Audit :8082
3 — Consent :8083
4 — Gateway :8080
5 — Frontend :4200
```

Orden de arranque recomendado: **0 (si no levantaste Docker por terminal) → 1 → 2 → 3 → 4 → 5**

> **Nota:** los servicios MPI, Audit y Consent arrancan con `-Dspring.profiles.active=dev`,
> que apunta a `localhost:5432`. Gateway no necesita perfil porque no tiene base de datos.

#### VS Code

1. `File → Open Folder` → raíz del repositorio.
2. VS Code sugerirá instalar las extensiones recomendadas (`.vscode/extensions.json`). Aceptar.
3. Esperar a que el servidor de lenguaje Java indexe los 4 proyectos Maven (~2 min primera vez).
4. Abrir `Run and Debug` (Ctrl+Shift+D) → seleccionar y lanzar cada configuración en orden:
   - `1 — MPI :8081`
   - `2 — Audit :8082`
   - `3 — Consent :8083`
   - `4 — Gateway :8080`
5. Para lanzar todos los servicios Java a la vez: usar el **compound** `Todos los servicios (sin infra Docker)`.

---

### Paso 3 — Levantar el frontend Angular

```bash
cd frontend
npm install          # solo la primera vez
npm start            # equivale a: ng serve --proxy-config proxy.conf.json
```

El frontend queda disponible en **http://localhost:4200**

El [proxy de desarrollo](frontend/proxy.conf.json) apunta las llamadas `/api/v1/` al Gateway en `http://localhost:8080`. La autenticación del portal usa Keycloak en `http://localhost:8180`.

---

### Resumen de puertos

| Servicio | Puerto | Perfil Spring |
|---|---|---|
| Gateway | 8080 | — |
| MPI | 8081 | `dev` |
| Audit | 8082 | `dev` |
| Consent | 8083 | `dev` |
| posta-adapter (FHIR) | 8091 | — (Docker) |
| clinica-adapter (FHIR) | 8092 | — (Docker) |
| Frontend | 4200 | — (Angular) |
| PostgreSQL | 5432 | — (Docker) |
| Redis | 6379 | — (Docker) |

---

### Flujo de demostración (DNI de prueba)

1. Abrir **http://localhost:4200/buscar**
2. Buscar DNI `71234567` → aparecen 2 establecimientos
3. Clic en **"Ver historia clínica completa"** → abre `/historia/71234567`
4. Se ven los 2 paneles FHIR (Posta + Clínica) con datos del simulador

---

### Tests

```bash
# Tests unitarios + integración de todos los servicios (requiere Docker para Testcontainers)
make test

# Solo un servicio
cd services/mpi && ./mvnw verify

# Tests E2E Playwright (requiere todo el stack corriendo)
make e2e

# Tests de carga k6 (requiere todo el stack corriendo + k6 instalado)
make test-load-mpi
make test-load-historia
make test-load-consent
```

---

## Estructura del repositorio

| Carpeta | Contenido |
|---|---|
| `services/gateway` | Orquestador: consent → MPI → FHIR adapters → audit |
| `services/mpi` | Índice Maestro de Pacientes (DNI ↔ establecimiento) |
| `services/consent` | Consentimiento informado (HMAC-SHA256 del DNI, Ley 29733) |
| `services/audit` | Registro de accesos inmutable |
| `simulators/` | HIS ficticios con adaptador FHIR R4 |
| `frontend/` | Angular 21 + PrimeNG 21 |
| `infra/` | Docker Compose (dev/prod), SQL de inicialización |
| `tests/e2e/` | Playwright |
| `tests/load/` | k6 |
| `docs/adr/` | Decisiones de arquitectura (ADR) |
| `.run/` | Configuraciones de ejecución compartidas (IntelliJ) |
| `.vscode/` | Configuraciones de ejecución compartidas (VS Code) |

Cada servicio tiene su `SPEC.md` (desarrollo basado en especificaciones): se escribe y aprueba antes de codificar.

---

## CI/CD

- **GitHub Actions** (`.github/workflows/ci.yml`): validación SQL, build + tests de los 4 servicios en paralelo, build Angular. Se ejecuta en cada push a `develop` y `main`.
- **Jenkins** (`Jenkinsfile`): build, tests, SonarQube, Quality Gate y despliegue manual desde `main`. Corre en la laptop: ver `infra/ci/README.md`.

## Ramas

```
feature/* → develop (pruebas) → main (producción)
```

## Ambientes

| Ambiente | Dónde | Comando |
|---|---|---|
| Desarrollo | Laptop (IDE + Docker infra) | ver arriba |
| QA / CI | GitHub Actions | automático en cada push |
| Producción | Azure Container Apps | aprobación manual en `main` |
