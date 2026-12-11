# Escalabilidad y plan de medición

## Frontend

Las rutas del portal cargan componentes con `loadComponent`. El build de producción configura `outputHashing: all`, lo que permite distribuir bundles versionados mediante CDN y conservarlos como inmutables. El HTML de entrada debe revalidarse para descubrir versiones nuevas. Los archivos copiados de `public/` pueden conservar su nombre entre builds. **[VERIFICAR]** Cabeceras Cache-Control/immutable efectivas y hits del CDN sobre archivos versionados; el hash por sí solo no configura el TTL. [Rutas](../frontend/src/app/app.routes.ts) · [Build](../frontend/angular.json) · [Checklist CDN](infra/cloudflare.md)

## Servicios y Gateway

El estado clínico y de sesión que necesitan las peticiones se resuelve con JWT, bases de datos y Redis. Este diseño permite añadir réplicas de los servicios por separado. En el Gateway la entrada MVC delega las llamadas de red a WebClient. Reactor solicita los resúmenes en paralelo y mantiene los resultados de sedes disponibles si una falla. Un timeout de conexión de 2 s y uno de respuesta configurable (5 s por defecto) acotan la espera. Audit registra en segundo plano; Consent decide si se permite continuar. [Orquestación](adr/0008-gateway-orquestacion-reactiva.md)

El script de escalado configura MPI, Audit, Consent y Gateway con mínimo 1, máximo 5 y objetivo de concurrencia HTTP 30. El despliegue de una imagen y la aplicación de la regla son pasos distintos. Registrar revisión, réplicas iniciales, intervalo bajo carga y vuelta a reposo en Azure Monitor. [Script](../infra/deploy/configure-scaling.sh) · [ADR-0013](adr/0013-autoescalado-horizontal.md)

## PostgreSQL

Cada servicio de datos es propietario de su base. Pueden compartir servidor físico. MPI divide los vínculos por DNI en tres rangos con límites inferiores 00000000, 40000000 y 70000000. Audit tiene seis particiones mensuales desde noviembre de 2026 hasta abril de 2027 inclusive y una partición DEFAULT. Para verificar la poda, comparar planes con predicado en la clave y registrar particiones leídas, filas, buffers y tiempo real. [SQL de prueba](evidencias/db/explain.sql) · [Modelos ER](analisis-diseno.md#modelos-físicos-por-servicio)

HikariCP limita cada instancia de MPI, Audit y Consent a cinco conexiones. Con cinco réplicas por servicio, el máximo teórico de estos tres pools suma 75. Keycloak, conexiones administrativas y migraciones deben presupuestarse aparte. Una réplica de lectura es una proyección para descargar búsquedas. La marca transaccional de solo lectura no crea ni enruta a una réplica por sí misma. **[VERIFICAR]** Topología y enrutamiento antes de declarar MPI-RF-06 validado. [ADR de datos](adr/0012-database-per-service.md) · [Configuración MPI](../services/mpi/src/main/resources/application.properties)

## Redis

| Servicio | Clave lógica y TTL | Lectura y actualización | Observación |
|---|---|---|---|
| MPI | Resultado de búsqueda por DNI, 10 min | Consulta Redis, en miss lee PostgreSQL y rellena. Invalida al registrar el vínculo. | Micrometer publica `mpi.cache.hit` y `mpi.cache.miss`. Tomar diferencias de contadores por intervalo. |
| Consent | Estado por HMAC del DNI, 60 s | Consulta Redis y recurre a PostgreSQL en miss. Un PUT elimina la entrada. | Comprobar el efecto con consulta, revocación y nueva lectura. Si falla la invalidación de Redis, revisar la ventana hasta el TTL. |

En ambos servicios la caída de Redis lleva al camino de base de datos. Para el MPI, calcular la proporción de aciertos como Δhit / (Δhit + Δmiss), usando la misma ventana y sumando réplicas. Una ventana sin consultas no produce una tasa. [SPEC MPI](../services/mpi/SPEC.md) · [SPEC Consent](../services/consent/SPEC.md)

## Plantilla de resultados k6

Usar los nombres de script presentes en [tests/load](../tests/load/README.md). Anotar commit, entorno, distribución de datos, escenario, duración, VUs alcanzados, tráfico real y estado inicial de la caché. Si un escenario usa menos VUs que el SPEC, conservar el resultado con su carga real. Adjuntar el resumen bruto y la gráfica de Azure de la misma ventana.

| Script | Objetivo del SPEC | VUs / RPS | p95 | Errores | Archivo previsto en docs/evidencias/rendimiento/ |
|---|---|---|---|---|---|
| mpi-load-test.js | MPI-RNF-01, 500 concurrentes; caché <200 ms y BD <500 ms | ____ | ____ | ____ | `mpi-k6.json` |
| historia-load-test.js | GW-RNF-01, 200 VUs, <2000 ms con sedes disponibles | ____ | ____ | ____ | `historia-k6.json` |
| consent-load-test.js | CONS-RNF-01, <100 ms | ____ | ____ | ____ | `consent-k6.json` |
| cache-comparison.js | Comparar hit y miss con tráfico comparable | ____ | ____ | ____ | `cache-k6.json` |

**Estado:** faltan mediciones adjuntas para estos cuatro escenarios.
