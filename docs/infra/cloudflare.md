# Cloudflare · checklist de verificación

**Estado:** configuración prevista para la zona `pnihce.xyz`. No se ha consultado ni modificado la cuenta. Completar cada fila con fecha, entorno y evidencia del panel. El portal construye rutas relativas `/api/v1/`; publicar un hostname `api` requiere verificar también cómo el origen del portal reenvía esas peticiones. El issuer de producción apunta a un dominio de Container Apps. **[VERIFICAR]** Compatibilidad entre issuer, redirecciones y `auth.pnihce.xyz`. [ADR de despliegue](../adr/0009-despliegue-azure-container-apps.md) · [Configuración del portal](../../frontend/src/app/core/auth/auth.config.ts)

| Hecho | Control | Qué debe verse | Espacio reservado para captura (desde docs/evidencias/) |
|---|---|---|---|
| ☐ | DNS de raíz, api y auth | Registrar el destino real de cada nombre de pnihce.xyz y dejar visibles los tres estados Proxied. Confirmar qué origen sirve el portal. | `cloudflare/13-dns.png` |
| ☐ | SSL/TLS Full (strict) | Comprobar que el origen presenta un certificado válido para el nombre usado. Capturar el modo seleccionado. | `cloudflare/13-tls.png` |
| ☐ | Always Use HTTPS | Capturar el ajuste y comprobar la redirección HTTP a HTTPS. | `cloudflare/13-https.png` |
| ☐ | HSTS | Capturar max-age y las opciones vigentes para subdominios. Identificar los hosts cubiertos. | `cloudflare/13-hsts.png` |
| ☐ | Reglas de caché de estáticos | Mostrar condiciones por ruta /assets/ y por extensión .js o .css. Limitar la larga duración a recursos versionados. Comprobar un segundo GET con sus cabeceras. | `cloudflare/13-estaticos.png` |
| ☐ | Bypass de /api | Incluir /api y sus subrutas. Comprobar que una respuesta clínica autenticada evita la caché compartida. Ocultar Authorization y el contenido clínico. | `cloudflare/13-api.png` |
| ☐ | WAF managed rules | Mostrar conjunto administrado y estado activo para la zona. Anotar el alcance disponible en el plan. | `cloudflare/13-waf.png` |
| ☐ | Rate limiting de pacientes | Mostrar la condición de /api/v1/pacientes y subrutas, umbral, intervalo y acción. Registrar valores reales y evidencia de eventos en una prueba autorizada. | `cloudflare/13-limite.png` |

**Registro de comprobación:** fecha ____ · responsable ____ · revisión desplegada ____ · resultado ____ . Usar datos sintéticos y ocultar credenciales, tokens y números de cuenta en las capturas.
