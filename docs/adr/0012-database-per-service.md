# ADR-0012: Database per service (aislamiento de datos entre microservicios)

- **Estado:** Aceptado
- **Fecha:** 2026-12-02

## Contexto

El principio **"database per service"** es uno de los tenets fundamentales del
patrón de microservicios: cada servicio debe ser **dueño exclusivo** de sus
datos, sin que otros servicios puedan acceder directamente al storage.

Hasta este sprint, los tres microservicios de dominio (`mpi`, `audit`, `consent`)
compartían **un mismo PostgreSQL database `pnihce`**, separándose solo por
*schema* (`mpi.*`, `audit.*`, `consent.*`). Aunque funcional, esta topología
permitía en teoría que un servicio hiciera un `JOIN` contra las tablas de otro
y violara el encapsulamiento de datos.

Los niveles clásicos de aislamiento de datos en microservicios son:

| Nivel | Modelo | Aislamiento | Costo |
|---|---|---|---|
| 1 | Tablas compartidas | Ninguno | Bajo |
| 2 | **Schema per service** (lo que teníamos) | Lógico débil | Bajo |
| 3 | **Database per service, mismo servidor** (decisión) | Lógico fuerte | Bajo |
| 4 | Server/instancia per service | Físico total | Alto |

## Decisión

Migrar al **nivel 3**: cada microservicio tiene su propia *database* dentro del
mismo PostgreSQL Flexible Server (`pg-pnihce`), pero **no comparte catálogo de
tablas con ningún otro servicio**.

### Topología resultante

```
┌────────────────────────────────────────────────────────┐
│  PostgreSQL Flexible Server (pg-pnihce, Brazil South)  │
│                                                        │
│   database mpi_db        database audit_db             │
│    └─ schema mpi          └─ schema audit              │
│                                                        │
│   database consent_db    database keycloak             │
│    └─ schema consent      └─ schemas de Keycloak       │
└──▲───────────▲────────────────▲────────────▲───────────┘
   │           │                │            │
┌──┴──┐    ┌──┴──┐          ┌──┴──┐      ┌──┴────┐
│ mpi │    │audit│          │cons │      │keycloak│
└─────┘    └─────┘          └─────┘      └───────┘
```

Un `JOIN` SQL entre `audit.acceso` y `mpi.vinculo_paciente` ahora es
**imposible**: están en databases separadas. Toda consulta cross-service se
canaliza obligatoriamente por la API REST del servicio dueño del dato.

### Configuración por servicio

Cada Container App recibe su propia `SPRING_DATASOURCE_URL`:

| Servicio | DB | Connection string |
|---|---|---|
| `mpi` | `mpi_db` | `jdbc:postgresql://pg-pnihce...:5432/mpi_db?sslmode=require` |
| `audit` | `audit_db` | `jdbc:postgresql://pg-pnihce...:5432/audit_db?sslmode=require` |
| `consent` | `consent_db` | `jdbc:postgresql://pg-pnihce...:5432/consent_db?sslmode=require` |
| `keycloak` | `keycloak` | sin cambios |

El bootstrap de las databases vacías se automatiza con
`infra/deploy/bootstrap-databases.sh` (idempotente, se puede re-ejecutar).

Flyway de cada servicio detecta la base vacía y aplica su `V1__init_*.sql` +
`V2__datos_prueba.sql` sin intervención.

## Alternativas descartadas

- **Nivel 4 (server per service)**: Azure Postgres Flexible B1ms cuesta ~$15
  USD/mes cada uno. Tres servidores = 45 USD/mes solo en BDs. El crédito de
  Azure for Students ($100) no alcanza. En **producción nacional** sí se
  recomienda escalar a este nivel para aislamiento físico total.
- **Mantener schema per service (nivel 2)**: era la configuración previa. Más
  simple pero violaba el principio de encapsulamiento de datos del enfoque
  microservicios. Un bug o una mala práctica podía terminar en un `JOIN`
  cross-service indeseado.
- **Databases en servidores distintos del mismo recurso group**: más caro sin
  beneficio adicional para el piloto; la unidad de falla sigue siendo el
  Resource Group.

## Consecuencias

### Positivas
- (+) **Encapsulamiento fuerte**: imposible leer datos de otro servicio por SQL.
- (+) Cada servicio puede evolucionar su schema sin coordinar con los otros.
- (+) Backups, migraciones y restauraciones son **independientes por servicio**.
- (+) Un bug de un servicio (p. ej. consumo de conexiones excesivo) no puede
  agotar la pool del servidor para otro (configurando connection limits
  por database en Postgres).
- (+) Alineado con la rúbrica académica de "arquitectura de microservicios".

### Negativas
- (−) No se pueden hacer **transacciones distribuidas** con un solo `BEGIN`.
  Para operaciones multi-servicio hay que usar *saga pattern* o aceptar
  consistencia eventual (ya era el caso: `historia federada` en el gateway
  consulta mpi, audit y consent por HTTP, no por SQL).
- (−) Imposible hacer `JOIN` entre tablas de servicios distintos (es
  intencional, pero puede sorprender a un dev que venga de monolitos).
- (−) Ligeramente más complejo el bootstrap inicial (3 databases en vez de 1).

### Mitigaciones
- Script idempotente `infra/deploy/bootstrap-databases.sh` que ejecuta
  `CREATE DATABASE IF NOT EXISTS` + Flyway al primer arranque.
- Diagramas C4 actualizados para reflejar la topología real.
- El gateway documenta en su README que **cualquier consulta cross-service
  debe pasar por el servicio dueño del dato** (no hay acceso directo a su BD).

## Nota sobre el entorno de desarrollo local

El `docker-compose.dev.yml` levanta **un único PostgreSQL** con los tres schemas
(`mpi`, `audit`, `consent`) en la misma database `pnihce`. Esto es intencional:
simplifica el setup local sin necesidad de crear tres databases manualmente.

La separación en databases distintas **aplica únicamente en Azure** (staging y
producción). El script `infra/deploy/bootstrap-databases.sh` crea las tres
databases cuando se hace el primer despliegue en el `pg-pnihce` Flexible Server.

Los tests de integración usan Testcontainers con un PostgreSQL efímero por
servicio, respetando el aislamiento (cada contenedor tiene solo sus propios
schemas).

## Trazabilidad

- Requisitos: `ARCH-RF-01` (aislamiento de datos entre microservicios).
- Código:
  - `infra/deploy/bootstrap-databases.sh`
  - `services/*/src/main/resources/application.properties`
  - `services/*/src/main/resources/db/migration/`
- Infraestructura: `rg-pnihce` → `pg-pnihce` → databases `mpi_db`, `audit_db`,
  `consent_db`, `keycloak`.
- ADR relacionado: `0009-despliegue-azure-container-apps.md`.
