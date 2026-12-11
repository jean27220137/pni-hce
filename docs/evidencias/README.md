# Índice de evidencias de evaluación

**[VERIFICAR] Numeración provisional.** La consigna pide dieciséis criterios. El repositorio no contiene la rúbrica completa con sus títulos y ponderaciones. Los temas de esta tabla organizan la recogida de evidencias. Contrastar el orden con la rúbrica oficial antes de entregar. ADR-0009 relaciona explícitamente despliegue con 3, 4 y 8, y escalabilidad de BD con 9.

Las rutas reservadas son relativas a esta carpeta. «Falta» significa que esa captura o reporte no estaba en el repositorio al preparar el índice. El código, los SVG, los scripts y los ejemplos de salida permiten inspección; los resultados de ejecución requieren su propio artefacto.

| N.º | Tema provisional | Evidencia disponible | Captura o reporte reservado | Estado y contenido esperado |
|---|---|---|---|---|
| 1 | Alcance y requisitos | [Requerimientos](../requerimientos.md) | `alcance/01-requisitos.png` | Falta. Matriz RF/RNF y recorrido del piloto. |
| 2 | Modelado | [Diagramas SVG y fuentes](../diagramas/) | `diseno/02-modelos.png` | Falta. Contexto, contenedores y secuencia federada. |
| 3 | Microservicios | [Arquitectura](../arquitectura.md) | `azure/03-servicios.png` | Falta. Container Apps, revisión activa y estado por servicio. |
| 4 | Despliegue | [Script de deploy](../../infra/deploy/deploy-azure.sh) | `azure/04-despliegue.png` | Falta. ACR y revisión con el mismo tag del build. |
| 5 | Identidad y roles | [Realm](../../infra/keycloak/README.md) | `portal/05-roles.png` | Falta. Login y acceso permitido o denegado según el rol. |
| 6 | Historia y firma | [Diseño](../analisis-diseno.md) | `portal/06-historia.png` | Falta. Dos sedes, secciones FHIR y tooltip de firma. |
| 7 | Consentimiento | [SPEC Consent](../../services/consent/SPEC.md) | `portal/07-revocacion.png` | Falta. Secuencia de confirmación y respuesta 403 posterior. |
| 8 | Escalado de servicios | [Reglas](../../infra/deploy/configure-scaling.sh) | `azure/08-replicas.png` | Falta. Azure Monitor con réplicas y ventana de carga. |
| 9 | Escalabilidad de datos | [SQL](db/explain.sql) · [Guía con resultados esperados](db/explain.md) | `db/09-planes.png` | Falta. EXPLAIN real de MPI y Audit con particiones y buffers. |
| 10 | Caché | [Escalabilidad](../escalabilidad.md) | `rendimiento/10-cache.png` | Falta. Contadores hit/miss y efecto de actualizar un vínculo. |
| 11 | Carga | [Scripts k6](../../tests/load/) | `rendimiento/11-k6.png` | Falta. Escenario, VUs, p95, tasa de error y umbrales. |
| 12 | Auditoría | [SPEC Audit](../../services/audit/SPEC.md) | `portal/12-accesos.png` | Falta. Acceso recién generado en Auditoría y Mis accesos. |
| 13 | DNS y protección | [Checklist](../infra/cloudflare.md) | `cloudflare/13-dns.png` | Falta. Raíz, api y auth con proxy; completar las tomas del checklist. |
| 14 | Calidad y CI | [Workflow](../../.github/workflows/ci.yml) | `ci/14-calidad.png` | Falta. GitHub Actions, Jenkins, Sonar y cobertura del mismo commit. |
| 15 | Pruebas de extremo a extremo | [Configuración](../../frontend/playwright.config.ts) | `e2e/index.html` | Falta. Reporte HTML de Playwright y detalle de pruebas. |
| 16 | Interfaz y accesibilidad | [SPEC UI](../../frontend/SPEC.md) | `portal/16-lighthouse.png` | Falta. Vista a 360 px y puntuaciones Lighthouse identificando ruta. |

## Archivos adicionales

- Cloudflare: las ocho rutas de captura están en el [checklist](../infra/cloudflare.md).
- Rendimiento: guardar los cuatro resúmenes JSON indicados en [escalabilidad](../escalabilidad.md#plantilla-de-resultados-k6).
- CI: añadir `ci/jenkins.png`, `ci/sonar.png` y `ci/frontend-lcov.info`. Registrar build, commit y cobertura global y de core.
- Portal: añadir `portal/06-sede-caida.png` (una sede disponible y otra caída), `portal/07-historia-403.png`, `portal/12-paciente.png` y `portal/alta-mpi.png` (atención seguida de lectura del vínculo).
- El diagrama existente [rg-pnihce.png](../../rg-pnihce.png) puede acompañar la evidencia de nube. Contrastar su fecha y recursos con la revisión que se evalúa.

Usar datos del piloto. Registrar entorno, fecha y commit y ocultar JWT, secretos, credenciales y datos personales reales.
