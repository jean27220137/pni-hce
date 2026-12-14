# Cloudflare para la demo de PNI-HCE

El portal académico está publicado en [pni-hce.jean-ramos-27.workers.dev](https://pni-hce.jean-ramos-27.workers.dev). Cloudflare asigna y resuelve el subdominio `workers.dev` de la cuenta. El piloto usa ese nombre gratuito. [Referencia de Workers](https://developers.cloudflare.com/workers/configuration/routing/workers-dev/)

## Configuración utilizada

- Cloudflare sirve el build Angular con Workers Static Assets. Las rutas del portal usan el fallback de aplicación de página única.
- El Worker redirige HTTP a HTTPS, devuelve HSTS y marca como inmutables los bundles con hash. El HTML de entrada conserva la política de revalidación de Static Assets.
- Las solicitudes de `/api/v1/` llegan por el mismo dominio y se reenvían mediante HTTPS al Gateway de Azure. El Worker impide almacenar estas respuestas en una caché compartida. Keycloak mantiene su issuer de Azure y acepta la URI de retorno y el origen exactos del portal de Cloudflare.
- Para publicar desde la raíz del repositorio, ejecuta `npm --prefix frontend ci`, `npm --prefix frontend run build -- --configuration production` y `wrangler deploy --config infra/cloudflare/wrangler.toml`. La configuración de Wrangler vive en el repositorio. La URI de retorno y el origen se agregan al cliente público `pnihce-portal` de Keycloak de cada ambiente.

## Evidencia para el criterio 10

| Control | Resultado comprobado | Qué capturar |
|---|---|---|
| DNS administrado | El subdominio `workers.dev` responde al abrir el enlace público. | Triggers del Worker con el enlace, o respuesta del resolvedor DNS y URL en el navegador. |
| HTTPS y HSTS | `308` de HTTP a HTTPS, y `Strict-Transport-Security: max-age=31536000` sobre HTTPS. | Ubicación del 308 y HSTS de la respuesta 200. |
| CDN y caché | Bundle JavaScript con nombre versionado, `CF-Cache-Status: HIT` e `immutable`. HTML de entrada con revalidación. | DevTools o terminal, mostrando solo las cabeceras de respuesta. |
| API | La solicitud anónima llegó al Gateway y devolvió `401`, `CF-Cache-Status: DYNAMIC` y `private, no-store`. La ruta de historia autenticada también devolvió `private, no-store`. | Estado, `CF-Cache-Status` y `Cache-Control`. |
| Autenticación | Inicio de sesión OIDC en navegador y canje de código HTTP 200 con una cuenta sintética. | Barra del portal público tras el retorno de Keycloak. Excluye código y tokens. |
| Consulta clínica | **[VERIFICAR]** El Gateway de Azure con imagen `8c8022d` devolvió `404` en rutas MPI/Consent y `403` en la historia de prueba, también al consultar directamente el Gateway. | Mantener el ensayo local para el flujo clínico hasta actualizar y comprobar el backend. |

La zona personalizada con registros raíz, API y autenticación propios, reglas de WAF administradas y límite por tasa queda **[VERIFICAR]**. El subdominio gratuito acredita DNS administrado por Cloudflare, entrega HTTPS y CDN sobre el portal publicado. La URL del Gateway permanece en el origen existente de Azure.
