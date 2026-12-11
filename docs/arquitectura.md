# Arquitectura de PNI-HCE

## C4 nivel 1 · Contexto

Profesionales, pacientes y auditores acceden al portal con responsabilidades distintas. La posta y la clínica son fuentes externas de información clínica. La plataforma integra sus respuestas bajo una identidad emitida por Keycloak.

![Límite de PNI-HCE y sistemas externos](diagramas/contexto.svg)

[Fuente PlantUML](diagramas/contexto.puml)

## C4 nivel 2 · Contenedores

Angular consume las API a través del Gateway. El portal se comunica directamente con Keycloak para OIDC. El Gateway comprueba el consentimiento y localiza las fuentes en MPI antes de recuperar FHIR. Los tres servicios de datos mantienen bases independientes en PostgreSQL. Redis acelera consultas de MPI y Consent. Los adaptadores de identidad RENIEC y CMP del piloto también son simulados. [Compose de desarrollo](../infra/docker-compose.dev.yml)

![Contenedores que participan en la consulta clínica](diagramas/contenedores.svg)

[Fuente PlantUML](diagramas/contenedores.puml)

## C4 nivel 3 · Componentes

### Gateway

La entrada HTTP usa Spring MVC y seguridad de método. HistoriaService compone tareas con Reactor y WebClient. Captura el usuario y el token antes de pasar al tramo asíncrono. Los controladores de paso encaminan las operaciones de MPI, Consent y Audit; WebClient incorpora el filtro Bearer. La validación de firma devuelve metadatos por sede. [Código Java](../services/gateway/src/main/java/pe/edu/unsch/pnihce/gateway)

![Componentes del Gateway en el recorrido clínico](diagramas/gateway.svg)

[Fuente PlantUML](diagramas/gateway.puml)

### MPI

MpiController valida la entrada y autoriza la operación. MpiService coordina repositorios, caché y métricas. La búsqueda puede resolverse en Redis; una escritura valida el establecimiento, registra el vínculo e invalida la entrada del DNI. [Código Java](../services/mpi/src/main/java/pe/edu/unsch/pnihce/mpi)

![Componentes del índice maestro](diagramas/mpi.svg)

[Fuente PlantUML](diagramas/mpi.puml)

## Despliegue Azure

Las líneas punteadas señalan destinos públicos previstos. El ADR incluye Static Web Apps, mientras que el script construye el frontend Nginx, publica la imagen en ACR y actualiza una **Container App** llamada `frontend`. El issuer de producción configurado utiliza actualmente un hostname de Container Apps. **[VERIFICAR]** Origen público efectivo, estado de Keycloak, Redis y PostgreSQL Flexible, certificados, revisión activa y mapeo DNS de la demo. La topología describe el repositorio y no acredita recursos activos. [Despliegue por componente](../infra/deploy/deploy-azure.sh) · [Checklist del borde](infra/cloudflare.md)

![Topología objetivo y alternativa de frontend implementada](diagramas/azure.svg)

[Fuente PlantUML](diagramas/azure.puml)

## Pipeline CI/CD

GitHub Actions valida SQL, servicios, simuladores y frontend en push y PR a main o develop. Jenkins detecta componentes afectados, ejecuta build y tests, analiza Java con JaCoCo y espera el Quality Gate de Maven. Para frontend consume LCOV mediante Sonar. Solo un build en main con componentes afectados pasa a la aprobación manual para publicar imagen y solicitar actualización de Container Apps. Una actualización con `--no-wait` requiere comprobar después la revisión activa. [Workflow](../.github/workflows/ci.yml) · [Jenkinsfile](../Jenkinsfile)

![Rutas de integración continua y despliegue manual](diagramas/pipeline.svg)

[Fuente PlantUML](diagramas/pipeline.puml)

## Registro de decisiones

| ADR | Decisión y relación con el código |
|---|---|
| [0001](adr/0001-alcance-piloto-ayacucho.md) | Piloto de dos establecimientos simulados en Ayacucho. |
| [0002](adr/0002-modelo-federado.md) | Las historias permanecen en origen; el índice localiza las sedes. |
| [0003](adr/0003-stack-tecnologico.md) | Stack del prototipo. La implementación del Gateway se precisa en ADR-0008. |
| [0004](adr/0004-alta-concurrencia-una-vm.md) | Diseño inicial para una VM. El despliegue posterior y las réplicas se precisan en ADR-0009 y ADR-0013. |
| [0005](adr/0005-firma-digital.md) | Firma en origen y verificación al leer. El código actual devuelve el estado de firma junto al Bundle. |
| [0006](adr/0006-ci-jenkins-sonarqube.md) | Jenkins, análisis estático y cobertura por servicio. |
| [0007](adr/0007-consentimiento-hash-sha256.md) | Seudonimización del consentimiento. El código vigente usa HMAC con clave. |
| [0008](adr/0008-gateway-orquestacion-reactiva.md) | Orquestación reactiva y rutas de paso desde el portal. |
| [0009](adr/0009-despliegue-azure-container-apps.md) | Topología objetivo Azure y entrada pública mediante Cloudflare. |
| [0010](adr/0010-firma-digital-pluggable.md) | Firma intercambiable y PKI local de demostración. |
| [0011](adr/0011-autenticacion-keycloak.md) | Autenticación OIDC y roles de Keycloak. |
| [0012](adr/0012-database-per-service.md) | Bases y usuarios separados por servicio. |
| [0013](adr/0013-autoescalado-horizontal.md) | Escalado horizontal por concurrencia HTTP. |
