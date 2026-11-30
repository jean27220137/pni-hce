# CLAUDE.md — reglas del proyecto PNI-HCE

## Contexto
Plataforma de interoperabilidad de historias clínicas electrónicas entre establecimientos de salud de Ayacucho (piloto). Modelo federado: la plataforma NO almacena historias clínicas, solo el índice DNI ↔ establecimiento y la auditoría.

## Metodología

### SDD (Spec-Driven Development)
1. Leer el `SPEC.md` del servicio antes de tocar código.
2. Si el cambio no está en el SPEC, actualizar primero el SPEC.
3. Cada requisito del SPEC (`MPI-RF-xx`, `AUD-RF-xx`, etc.) debe tener al menos un test que lo cubra.
4. La trazabilidad SPEC ↔ test ↔ código se verifica en cada PR.

Documento guía: `docs/metodologia/sdd.md`.

### SCRUM
El prototipo se organizó en **5 sprints** de 1 semana cada uno:

| Sprint | Entregable principal |
|---|---|
| 1 | MPI (RF-01..06) + PostgreSQL particionado + Flyway |
| 2 | Audit + Consent + hash SHA-256 (Ley 29733) |
| 3 | Gateway + Angular/PrimeNG + simuladores FHIR |
| 4 | CI/CD (Jenkins + SonarQube + JaCoCo) + k6 |
| 5 | Despliegue Azure Container Apps + Cloudflare + informe |

Detalle y reflexiones por sprint en `docs/metodologia/scrum.md`.

## Stack
- **Backend:** Java 21, Spring Boot 4, Maven
- **Datos:** PostgreSQL 16 (particionamiento por rango de DNI), Redis 7
- **Interoperabilidad:** HAPI FHIR R4
- **Frontend:** Angular 22 + PrimeNG 22
- **Infra local:** Docker Compose
- **CI/CD:** Jenkins + SonarQube (laptop), GitHub Actions (nube)
- **Cloud (demo):** Azure Container Apps + PostgreSQL Flexible + Cache for Redis + Static Web Apps
- **DNS/CDN:** Cloudflare
- **Pruebas de carga:** k6

## Convenciones
- Paquetes: `pe.edu.unsch.pnihce.<servicio>`
- API: `/api/v1/<recurso>`, JSON, errores con RFC 7807 (Problem Details)
- Nunca registrar DNI ni nombres completos en logs (enmascarar `7***1234`).
- Migraciones de base de datos con Flyway, nunca `ddl-auto=update`.
- Tests: JUnit 5 + Testcontainers para integración.
- Commits: Conventional Commits (`feat:`, `fix:`, `docs:`, `ci:`).

## CI/CD (Jenkins + SonarQube)
- Pipeline definido en `Jenkinsfile` (raíz).
- Infra Jenkins/Sonar en `infra/ci/docker-compose.ci.yml` (corre en la laptop).
- Etapas: Checkout → Build + tests (`mvn verify`) → SonarQube → Quality Gate → Deploy manual a Azure.
- Cada microservicio reporta cobertura JaCoCo a Sonar con `projectKey=pni-hce-<servicio>`.
- `main` requiere aprobación manual para desplegar.

## Fuera de alcance del prototipo (solo proyección en el informe)
Kafka, Kubernetes, AKS, nodos regionales adicionales al nodo Sur, chatbot con IA.
