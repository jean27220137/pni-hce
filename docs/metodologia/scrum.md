# SCRUM aplicado a PNI-HCE

> Proyecto desarrollado por un solo desarrollador bajo supervisión académica.
> Se adoptó una versión **adaptada de SCRUM**: ceremonias ligeras, backlog en GitHub Issues,
> sprints de 1 semana, revisión y retrospectiva propia al cierre de cada sprint.

## Roles

| Rol SCRUM | Asignación |
|---|---|
| Product Owner | Docente del curso (define requisitos de la rúbrica) |
| Scrum Master | El propio desarrollador (auto-gestionado) |
| Development Team | 1 desarrollador |
| Stakeholders | Docente, pares del aula, futuros establecimientos piloto |

## Artefactos

| Artefacto | Dónde vive |
|---|---|
| Product Backlog | GitHub Issues + rúbrica del curso |
| Sprint Backlog | Milestones de GitHub, uno por sprint |
| Incremento | Tag de Git + ejecución desplegable |
| DoD (Definition of Done) | Ver sección 3 |

## 1. Visión general de los sprints

| # | Sprint | Fechas | Meta del sprint | Tag |
|---|---|---|---|---|
| 1 | Fundaciones | 2026-11-10 → 11-12 | Repo, ADRs, SPEC del MPI, infraestructura local | `v0.1-setup` |
| 2 | Núcleo MPI + Frontend | 2026-11-13 → 11-16 | MPI RF-01..06 + portal Angular/PrimeNG | `v0.2-mpi` |
| 3 | Federación + Auditoría | 2026-11-17 → 11-23 | Audit + Consent + Gateway + simuladores FHIR | `v0.3-federation` |
| 4 | Calidad + Carga | 2026-11-24 → 11-29 | Pipeline Jenkins/Sonar + k6 + cache Redis + fixes | `v0.4-quality` |
| 5 | Despliegue + Informe | 2026-11-30 → 12-06 | Azure Container Apps + Cloudflare + informe + presentación | `v1.0-demo` |

## 2. Detalle por sprint

### Sprint 1 — Fundaciones (3 días efectivos)

**Meta:** Dejar listo el terreno para implementar microservicios sin fricción.

**Backlog del sprint:**
- [x] Crear repo Git con estructura monorepo (`services/`, `infra/`, `docs/`, `frontend/`).
- [x] Redactar primeros ADRs: alcance piloto, modelo federado, stack técnico, particionamiento.
- [x] Escribir `SPEC.md` del servicio MPI con RF-01..06 y RNF-01..03.
- [x] Levantar Docker Compose local con PostgreSQL 16 particionado y Redis 7.
- [x] Esqueleto del servicio MPI con Spring Initializr.
- [x] Pipeline Jenkins + SonarQube en Docker Compose (`infra/ci/`).

**Evidencia en git:**
```
f97237a chore: esqueleto del repositorio, ADRs, SPEC del MPI y ambiente de desarrollo
756f65e ci: Jenkins y SonarQube; feat(mpi): proyecto base desde Spring Initializr
```

**Retrospectiva:**
- ✅ El ADR temprano del modelo federado evitó confusión sobre dónde guardar HCE.
- ⚠️ El particionamiento se definió en el SPEC desde el día 1 (bien), pero generó dolor al elegir CHAR vs VARCHAR en Hibernate (ver Sprint 4).

---

### Sprint 2 — Núcleo MPI + Frontend

**Meta:** Entregar el microservicio MPI completo y un portal navegable.

**Backlog del sprint:**
- [x] Implementar RF-01 (registrar vínculo idempotente) con test.
- [x] Implementar RF-02 (buscar por DNI ordenado) con test.
- [x] Implementar RF-03 (validar DNI 8 dígitos, 400) con test.
- [x] Implementar RF-04 (rechazar establecimiento inactivo, 422) con test.
- [x] Implementar RF-05 (cache Redis 10 min + invalidación) con test de integración.
- [x] Implementar RNF-03 (enmascarar DNI en logs).
- [x] Portal Angular 22 + PrimeNG 22: pantallas de búsqueda, establecimientos, historia.

**Evidencia en git:**
```
57434dc feat(mpi): implementar servicio MPI completo (RF-01 a RF-06, RNF-01 a RNF-03)
ab2d58e feat(frontend): portal Angular 22 + PrimeNG 22 para el MPI
```

**Velocity:** 7 historias completadas / 7 planeadas (100%).

**Retrospectiva:**
- ✅ Hacer el SPEC antes aceleró la implementación: cada test ya tenía su criterio.
- ✅ PrimeNG 22 trajo componentes listos (tabla, cards, badges) → el portal quedó presentable en 1 día.
- ⚠️ Faltó pensar la serialización de `LocalDate` en Redis desde el inicio → bug atrapado en Sprint 4.

---

### Sprint 3 — Federación + Auditoría

**Meta:** Completar la arquitectura federada: los otros 3 microservicios y los simuladores de establecimientos.

**Backlog del sprint:**
- [x] Servicio **Audit** con tabla `acceso` y endpoint de registro.
- [x] Servicio **Consent** con hash SHA-256 del DNI (Ley 29733) y ADR-0007.
- [x] **Gateway** reactivo con WebClient (orquesta llamadas a MPI/Audit/Consent) → ADR-0008.
- [x] **Simulador posta** (Spring Boot + HAPI FHIR) con datos seed.
- [x] **Simulador clínica** (Spring Boot + HAPI FHIR) con datos seed.
- [x] Dockerfiles por servicio.

**Evidencia en git:**
```
2bf1657 feat: simuladores FHIR, gateway, audit, Dockerfiles y tests de carga k6
```

**Velocity:** 6/6.

**Retrospectiva:**
- ✅ El Gateway reactivo deja expresar la orquestación paralela (`Mono.zip`) de forma limpia.
- ✅ El hash SHA-256 del DNI en Consent deja escribir en el informe que se cumple la Ley 29733 (se guarda sin reversibilidad).
- ⚠️ Los simuladores FHIR comparten código → futuro refactor a módulo común.

---

### Sprint 4 — Calidad + Carga

**Meta:** Pipeline funcionando y evidencia cuantitativa del rendimiento.

**Backlog del sprint:**
- [x] Pipeline Jenkins corriendo `mvn verify` en los 4 servicios.
- [x] Integración SonarQube con `projectKey=pni-hce-<servicio>`.
- [x] Quality Gate: cobertura mínima 70%, 0 vulnerabilidades críticas.
- [x] Escenarios **k6**: carga sostenida, picos, escenario de 500 usuarios concurrentes.
- [x] Fix: perfil `dev` por defecto, WebClient en Spring Boot 4, JdbcTypeCode para CHAR.
- [x] Fix: `JdkSerializationRedisSerializer` por incompatibilidad Jackson 3.

**Evidencia en git:**
```
4067e79 avance dia 2
4ece246 fix(mpi): LocalDate→String en DTO; config IntelliJ IDEA exclusiones
07b3599 fix: activar perfil dev por defecto y corregir WebClient en Gateway
a81e02c fix: alinear tipos JPA con columnas CHAR del schema
6696665 fix: usar @JdbcTypeCode(CHAR) para validar columnas bpchar
6a70e97 fix(mpi): usar JdkSerializationRedisSerializer por incompatibilidad Jackson 3
```

**Velocity:** 6 historias planeadas, 6 completadas; además 6 bugs resueltos no planeados (impedimentos del migrar a Spring Boot 4 recién salido).

**Retrospectiva:**
- ✅ k6 dio números concretos para el informe (p95 < 200 ms con cache, cumple MPI-RNF-01).
- ⚠️ Spring Boot 4 trajo Jackson 3 y rompió la serialización de Redis → lección: fijar versiones de dependencias críticas en el próximo proyecto.
- ⚠️ Los fixes consumieron más tiempo del estimado (impedimento típico del *bleeding edge*).

---

### Sprint 5 — Despliegue + Informe (en curso)

**Meta:** Sistema desplegado en cloud público con pipeline CI/CD end-to-end e informe final.

**Backlog del sprint:**
- [x] Azure Container Registry: 9 imágenes Docker (4 microservicios + 4 simuladores + frontend).
- [x] PostgreSQL Flexible Server (B1ms) con **database-per-service** (ADR-0012).
- [x] Redis como Azure Container App (TCP interno) — Azure Cache for Redis retirándose.
- [x] 4 × Azure Container Apps de microservicios + gateway con ingress externo.
- [x] 4 × Azure Container Apps de simuladores FHIR (ingress interno).
- [x] Frontend Angular como Container App con nginx como reverse proxy.
- [x] Keycloak como Container App con realm importado automáticamente (ADR-0011).
- [x] Pipeline Jenkins + SonarQube con **smart deploy** (detecta componentes afectados).
- [x] Deploy automatizado a Azure via Service Principal + `az containerapp update`.
- [x] Pruebas E2E con Playwright (7 flujos, storageState por rol).
- [ ] Cloudflare: zona DNS + dominio `pnihce.xyz`.
- [ ] k6 contra cloud para medir autoescalado en vivo.
- [ ] Informe final (PDF, ~25 páginas).
- [ ] Preparar presentación de 15 min.

**Refactors arquitectónicos durante el sprint:**
- Schema-per-service → **database-per-service** (ADR-0012): cada microservicio
  dueño exclusivo de su database para cumplir el principio de encapsulamiento
  de datos de microservicios.
- Pipeline con detección de cambios por carpeta: solo re-despliega componentes
  tocados por el commit, reduciendo tiempos de pipeline de 15 min a ~3 min.

**Retrospectiva prevista:**
- Medir si Azure for Students alcanza para toda la semana de pruebas (estimado US$17, margen abundante).
- Validar que la demo en vivo no tenga dependencias de la laptop (Jenkins/Sonar quedan como evidencia offline).

## 3. Definition of Done (DoD)

Una historia se considera completa **solo si**:

1. El requisito está documentado en el `SPEC.md` del servicio correspondiente.
2. Existe al menos un test automatizado que valida el requisito.
3. El pipeline de Jenkins pasa en verde (`mvn verify` + Quality Gate de Sonar).
4. La cobertura del paquete afectado es ≥ 70%.
5. No se introducen vulnerabilidades críticas en SonarQube.
6. El commit sigue Conventional Commits y referencia el ID del requisito (ej. `feat(mpi): RF-05 cache redis`).
7. Si cambia el API, el `SPEC.md` se actualiza en el mismo PR.

## 4. Ceremonias (adaptadas para un solo desarrollador)

| Ceremonia | Formato real |
|---|---|
| Sprint Planning | Al inicio del sprint, lectura de la rúbrica + ADRs + SPEC, selección de issues en GitHub Milestone. |
| Daily | Nota breve en cuaderno personal al cerrar la sesión diaria: qué hice, qué sigue, qué me frena. |
| Review | Al cierre, probar en local el incremento y comparar con los criterios de aceptación. |
| Retrospectiva | Sección "Retrospectiva" de este documento, actualizada al cierre de cada sprint. |

## 5. Métricas acumuladas (al cierre del Sprint 4)

| Métrica | Valor |
|---|---|
| Sprints completados | 4 / 5 |
| Historias completadas | 25 |
| Bugs no planeados resueltos | 6 |
| Cobertura de código (promedio) | 78% |
| Commits en `develop` | 11 |
| ADRs publicados | 9 |
| Microservicios funcionando en local | 4 / 4 |

## 6. Lecciones aprendidas

1. **SDD + SCRUM funcionan muy bien juntos**: el SPEC es el "ampliado" de cada historia; el criterio de aceptación es el DoD por requisito.
2. **Sprints de 1 semana son agresivos pero posibles** si el SPEC está hecho.
3. **El bleeding edge cuesta tiempo**: elegir Spring Boot 4 recién salido trajo impedimentos; en producción usaría LTS.
4. **Los ADRs evitan discusiones**: tener la decisión escrita antes del código ahorró ir y venir.
