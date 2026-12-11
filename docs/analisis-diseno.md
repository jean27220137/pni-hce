# Análisis y diseño

## Casos de uso

La autenticación precede a las operaciones clínicas. El permiso para entrar a una vista depende del rol; la lectura de historia exige además el consentimiento del paciente. El paciente consulta auditoría propia, mientras el auditor consulta el registro institucional. [SPEC del portal](../frontend/SPEC.md)

![Actores y operaciones del piloto](diagramas/casos-uso.svg)

[Fuente PlantUML](diagramas/casos-uso.puml)

## Modelo de dominio

El MPI responde **dónde** existe una historia. El vínculo asocia un DNI con el identificador local que necesita el adaptador. Consent responde **si** se permite la consulta. Audit conserva **quién** consultó, **cuándo**, **dónde** y con qué resultado. El Bundle se obtiene en el momento de la consulta.

![Entidades del dominio y relaciones conceptuales](diagramas/dominio.svg)

[Fuente PlantUML](diagramas/dominio.puml)

## Modelos físicos por servicio

### mpi_db

`mpi.establecimiento` tiene un código RENIPRESS único. Un establecimiento admite muchos vínculos. La unicidad de DNI y establecimiento impide dos vínculos para el mismo par. La clave primaria compuesta incluye la clave de partición. V2 aporta datos iniciales. [Flyway MPI](../services/mpi/src/main/resources/db/migration)

![Tablas y relación de mpi_db](diagramas/er-mpi.svg)

[Fuente PlantUML](diagramas/er-mpi.puml)

### audit_db

V2 añade el usuario y V3 bloquea actualizaciones y eliminaciones con un trigger. V4 recrea la tabla por mes con clave primaria compuesta y reinstala el trigger. V5 añade el HMAC opcional e indexado. Los eventos históricos cuyo HMAC es nulo quedan fuera de la búsqueda por paciente. [Flyway Audit](../services/audit/src/main/resources/db/migration)

![Tabla particionada de accesos con columna HMAC](diagramas/er-audit.svg)

[Fuente PlantUML](diagramas/er-audit.puml)

### consent_db

Un hash identifica una única fila de estado vigente. V2 elimina los consentimientos con hash antiguo al pasar a HMAC. El servicio calcula el nuevo identificador en Java. Las tres bases se relacionan mediante las API; no existen claves foráneas entre ellas. [Flyway Consent](../services/consent/src/main/resources/db/migration) · [ADR-0012](adr/0012-database-per-service.md)

![Tabla de consentimiento vigente](diagramas/er-consent.svg)

[Fuente PlantUML](diagramas/er-consent.puml)

## Secuencias

### Historia federada

El Gateway consulta Consent antes que MPI. Por cada establecimiento invoca `Patient/{id}/$summary`, verifica el JWS de la cabecera `X-FHIR-Bundle-Signature` y devuelve el resultado por sede. Un adaptador que falla produce `disponible=false`. El código entrega el Bundle con el resultado de verificación incluso si la firma resulta inválida. Se registra el intento de acceso a Audit de forma asíncrona. [Implementación del Gateway](../services/gateway/src/main/java/pe/edu/unsch/pnihce/gateway/service/HistoriaService.java)

![Autorización, localización y lectura federada](diagramas/historia.svg)

[Fuente PlantUML](diagramas/historia.puml)

### Registro y revocación de consentimiento

El mismo PUT crea o actualiza. El portal solicita confirmación para REVOKED. La escritura invalida la clave de Redis. La siguiente consulta a Historia vuelve a comprobar la decisión. [ConsentService](../services/consent/src/main/java/pe/edu/unsch/pnihce/consent/service/ConsentService.java)

![Otorgar, cancelar la revocación o confirmarla](diagramas/consentimiento.svg)

[Fuente PlantUML](diagramas/consentimiento.puml)

### Login OIDC

El portal usa el cliente público `pnihce-portal`, flujo de código y PKCE. La configuración selecciona el issuer según el hostname. El backend valida el token y aplica sus permisos independientemente de la navegación del frontend. [Configuración OIDC](../frontend/src/app/core/auth/auth.config.ts) · [Realm](../infra/keycloak/README.md)

![Flujo de autorización del portal](diagramas/login.svg)

[Fuente PlantUML](diagramas/login.puml)

### Alta automática

Los dos simuladores exponen POST /atenciones y generan un identificador local. Intentan el PUT de vinculación con client credentials y responden sin esperar el resultado; el controlador no persiste una nueva historia FHIR. El Gateway acepta SERVICIO, pero el PUT del MPI exige un rol clínico o administrativo. Un 200 del simulador no acredita que se haya creado el vínculo. [Controlador MPI](../services/mpi/src/main/java/pe/edu/unsch/pnihce/mpi/api/MpiController.java) · [Simuladores](../simulators)

![Alta asíncrona y divergencia de autorización](diagramas/alta-mpi.svg)

[Fuente PlantUML](diagramas/alta-mpi.puml)

### Quién vio mi historia

Gateway y Audit deben compartir la clave HMAC. El Gateway calcula el identificador al registrar el acceso; en la lectura Audit lo deriva del claim del token. La consulta limita la página a 100 filas y ordena por fecha descendente. [Controlador de Audit](../services/audit/src/main/java/pe/edu/unsch/pnihce/audit/api/AuditController.java)

![Consulta de auditoría del propio paciente](diagramas/mis-accesos.svg)

[Fuente PlantUML](diagramas/mis-accesos.puml)
