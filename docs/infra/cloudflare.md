# Cloudflare — PNI-HCE (pnihce.online)

## Arquitectura de dominios

| Dominio | Destino | Uso |
|---|---|---|
| `pnihce.online` | Worker → Angular SPA + proxy `/api/v1/` | Portal principal |
| `www.pnihce.online` | Worker → misma SPA | Alias www |
| `api.pnihce.online` | Worker → Gateway Azure | API directa (apps, curl, k6) |
| `auth.pnihce.online` | Worker → Keycloak Azure | OIDC identity provider |
| `pni-hce.jean-ramos-27.workers.dev` | workers.dev fallback | Respaldo / pruebas |

## Estado de la zona

La zona `pnihce.online` fue creada con:
- **Zone ID:** `b2369999db6968d5dd9aac9f3583dc16`
- **Account ID:** `c1ac87552f519b985b968c475d379228`
- **Nameservers:** `carol.ns.cloudflare.com` / `kaiser.ns.cloudflare.com` (en propagación)

Una vez que los NS propaguen y la zona esté **Active**, el `wrangler deploy` activa las rutas automáticamente.

## Despliegue

```bash
# 1. Compilar el frontend
npm --prefix frontend ci
npm --prefix frontend run build -- --configuration production

# 2. Login en Cloudflare (interactivo, solo la primera vez)
wrangler login

# 3. Desplegar el Worker con assets
wrangler deploy --config infra/cloudflare/wrangler.toml

# 4. Verificar workers.dev (siempre disponible)
curl -sI https://pni-hce.jean-ramos-27.workers.dev/ | grep -E "^(HTTP|cf-cache|strict-transport)"
```

## DNS en Cloudflare (configurar manualmente o con API)

Una vez Active la zona, crear estos registros (Cloudflare proxy = orange cloud):

| Tipo | Nombre | Valor | Proxy |
|---|---|---|---|
| CNAME | `@` (pnihce.online) | `pni-hce.jean-ramos-27.workers.dev` | ✅ |
| CNAME | `www` | `pni-hce.jean-ramos-27.workers.dev` | ✅ |
| CNAME | `api` | `pni-hce.jean-ramos-27.workers.dev` | ✅ |
| CNAME | `auth` | `pni-hce.jean-ramos-27.workers.dev` | ✅ |

```bash
# Con Cloudflare API (reemplazar $CF_TOKEN con tu API Token, zona activa requerida):
ZONE=b2369999db6968d5dd9aac9f3583dc16
for sub in "" "www." "api." "auth."; do
  curl -sX POST "https://api.cloudflare.com/client/v4/zones/$ZONE/dns_records" \
    -H "Authorization: Bearer $CF_TOKEN" -H "Content-Type: application/json" \
    -d "{\"type\":\"CNAME\",\"name\":\"${sub}pnihce.online\",\"content\":\"pni-hce.jean-ramos-27.workers.dev\",\"proxied\":true}"
done
```

## ✅ Checklist de seguridad (configurar en Dashboard Cloudflare)

### SSL/TLS
- [ ] **SSL/TLS mode**: Full (strict) — `Dashboard > SSL/TLS > Overview`
- [ ] **Always Use HTTPS**: On — `SSL/TLS > Edge Certificates`
- [ ] **HSTS**: Enable, `max-age=63072000`, Include subdomains, Preload — `SSL/TLS > Edge Certificates > HSTS`
- [ ] **Minimum TLS Version**: TLS 1.2 — `SSL/TLS > Edge Certificates`

El Worker ya añade `Strict-Transport-Security: max-age=63072000; includeSubDomains; preload` en cada respuesta.

### Caché
- [ ] Verificar `CF-Cache-Status: HIT` en bundles con hash:
  ```bash
  curl -sI "https://pnihce.online/" | grep -i cf-cache
  # HTML: MISS o DYNAMIC (correcto, no-cache en index.html)
  # JS/CSS con hash: HIT (immutable en Worker)
  ```

### WAF y Rate Limiting

> Configurar en `Dashboard > Security > WAF`

- [ ] **WAF Managed Rules**: Habilitar conjunto "Cloudflare Managed Ruleset" (Plan Free: habilitar)
- [ ] **Rate Limiting Rule** (plan Free usa "Rate Limiting" básico):
  - Matching: `http.request.uri.path contains "/api/v1/pacientes"`
  - Rate: 30 req / 10 s por IP
  - Action: Block (429)

```bash
# Con API (reemplazar $CF_TOKEN):
ZONE=b2369999db6968d5dd9aac9f3583dc16
curl -sX POST "https://api.cloudflare.com/client/v4/zones/$ZONE/rate_limits" \
  -H "Authorization: Bearer $CF_TOKEN" -H "Content-Type: application/json" \
  -d '{
    "disabled": false,
    "description": "Rate limit /api/v1/pacientes",
    "match": {"request": {"methods": ["GET","POST"], "url_pattern": "api.pnihce.online/api/v1/pacientes*"}},
    "threshold": 30,
    "period": 10,
    "action": {"mode": "ban", "timeout": 60}
  }'
```

## Keycloak — hostname para auth.pnihce.online

Configurar en Azure Container App (Keycloak) estas variables de entorno:

```
KC_HOSTNAME=auth.pnihce.online
KC_PROXY_HEADERS=xforwarded
KC_HOSTNAME_STRICT=false
KC_HTTP_ENABLED=true
```

Luego ejecutar `sync-realm-azure.sh` para añadir `https://pnihce.online/*` como redirect URI:

```bash
KC_URL=https://keycloak.orangesmoke-13750eaa.brazilsouth.azurecontainerapps.io \
KC_ADMIN_USER=admin \
KC_ADMIN_PASSWORD=<secret> \
PORTAL_REDIRECT="https://pnihce.online/*" \
PORTAL_ORIGIN="https://pnihce.online" \
bash infra/keycloak/sync-realm-azure.sh
```

## Verificación completa (ejecutar cuando la zona esté Active)

```bash
# 1. DNS
nslookup pnihce.online 1.1.1.1
nslookup api.pnihce.online 1.1.1.1
nslookup auth.pnihce.online 1.1.1.1

# 2. HTTPS + HSTS + cache
curl -sI https://pnihce.online/ | grep -E "^(HTTP|strict-transport|cf-cache|cache-control)"

# 3. Redirect HTTP→HTTPS (308)
curl -sI http://pnihce.online/ | grep -E "^(HTTP|location)"

# 4. Bundle JS inmutable
JS_URL=$(curl -s https://pnihce.online/ | grep -oP 'src="[^"]+main[^"]+\.js"' | head -1 | sed 's/src="//' | sed 's/"//')
curl -sI "https://pnihce.online/$JS_URL" | grep -E "^(cf-cache|cache-control)"
# Esperado: CF-Cache-Status: HIT, Cache-Control: public, max-age=31536000, immutable

# 5. API health (Gateway)
curl -sf https://api.pnihce.online/actuator/health | python3 -m json.tool
# Esperado: {"status":"UP",...}

# 6. Auth OIDC discovery
curl -sf https://auth.pnihce.online/realms/pni-hce/.well-known/openid-configuration \
  | python3 -c "import sys,json; d=json.load(sys.stdin); print(d['issuer'])"
# Esperado: https://auth.pnihce.online/realms/pni-hce
```

## Evidencias para criterio 10

| Control | Mecanismo | Estado |
|---|---|---|
| DNS administrado | Zona pnihce.online en Cloudflare, NS carol/kaiser | 🔄 Propagando |
| HTTPS y HSTS | Worker: 308 HTTP→HTTPS, HSTS 2 años + preload | ✅ Workers.dev |
| CDN y caché inmutable | Bundles con hash: `immutable`, HTML: `no-cache` | ✅ Workers.dev |
| Bypass caché /api | `private, no-store` en todas las respuestas de API | ✅ Workers.dev |
| WAF + rate limit | Cloudflare Managed Ruleset + regla /pacientes | ☑ Checklist arriba |
| Dominio propio TLS | pnihce.online con cert Cloudflare (Full strict) | ☑ Cuando Active |
| Autenticación OIDC | auth.pnihce.online proxy a Keycloak | ☑ Cuando Active |
| API dedicada | api.pnihce.online proxy a Gateway Azure | ☑ Cuando Active |
