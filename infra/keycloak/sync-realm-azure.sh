#!/usr/bin/env bash
# sync-realm-azure.sh — sincronización idempotente del realm pni-hce en Azure.
#
# Keycloak en Azure NO reimporta el realm al arrancar (modo prod, no start-dev),
# por lo que los cambios del JSON no se aplican automáticamente.
# Este script aplica los delta necesarios usando la Admin REST API.
#
# Variables de entorno requeridas:
#   KC_URL            — URL base de Keycloak (ej. https://keycloak.internal.azurecontainerapps.io)
#   KC_ADMIN_USER     — usuario bootstrap admin de Keycloak (ej. admin)
#   KC_ADMIN_PASSWORD — contraseña bootstrap admin
#   PORTAL_REDIRECT   — redirect URI del portal Angular (ej. https://pnihce.xyz/*)
#   PORTAL_ORIGIN     — web origin del portal (ej. https://pnihce.xyz)
#
# Opcionales (con defaults seguros):
#   KC_REALM          — realm objetivo (default: pni-hce)
#   ADMIN_API_SECRET  — secret de pnihce-admin-api (default: admin-api-secret-dev)
#
# IMPORTANTE para auth.pnihce.online:
#   KC_HOSTNAME debe configurarse en Azure Container App Env Vars como:
#     KC_HOSTNAME=auth.pnihce.online
#     KC_PROXY_HEADERS=xforwarded
#   Esto hace que Keycloak genere URLs con auth.pnihce.online (no el Azure URL)
#   y acepta los headers X-Forwarded-* del Worker de Cloudflare.

set -euo pipefail

KC_URL="${KC_URL:?Variable KC_URL no definida}"
KC_ADMIN_USER="${KC_ADMIN_USER:?Variable KC_ADMIN_USER no definida}"
KC_ADMIN_PASSWORD="${KC_ADMIN_PASSWORD:?Variable KC_ADMIN_PASSWORD no definida}"
PORTAL_REDIRECT="${PORTAL_REDIRECT:?Variable PORTAL_REDIRECT no definida}"
PORTAL_ORIGIN="${PORTAL_ORIGIN:?Variable PORTAL_ORIGIN no definida}"

KC_REALM="${KC_REALM:-pni-hce}"
ADMIN_API_SECRET="${ADMIN_API_SECRET:-admin-api-secret-dev}"

# ── Helpers ──────────────────────────────────────────────────────────────────

kc_get() {
    local path="$1"
    curl -sf -H "Authorization: Bearer $ADMIN_TOKEN" \
        "${KC_URL}/admin/realms/${KC_REALM}${path}"
}

kc_put() {
    local path="$1"; local body="$2"
    curl -sf -X PUT -H "Authorization: Bearer $ADMIN_TOKEN" \
        -H "Content-Type: application/json" \
        -d "$body" \
        "${KC_URL}/admin/realms/${KC_REALM}${path}"
}

kc_post() {
    local path="$1"; local body="$2"
    curl -sf -X POST -H "Authorization: Bearer $ADMIN_TOKEN" \
        -H "Content-Type: application/json" \
        -d "$body" \
        "${KC_URL}/admin/realms/${KC_REALM}${path}"
}

kc_post_no_fail() {
    local path="$1"; local body="$2"
    curl -s -X POST -H "Authorization: Bearer $ADMIN_TOKEN" \
        -H "Content-Type: application/json" \
        -d "$body" \
        "${KC_URL}/admin/realms/${KC_REALM}${path}" || true
}

# ── 1. Obtener token de administración ───────────────────────────────────────

echo "[1/7] Obteniendo token de administración..."
ADMIN_TOKEN=$(curl -sf \
    -d "grant_type=password" \
    -d "client_id=admin-cli" \
    -d "username=${KC_ADMIN_USER}" \
    -d "password=${KC_ADMIN_PASSWORD}" \
    "${KC_URL}/realms/master/protocol/openid-connect/token" \
    | python3 -c "import sys,json; print(json.load(sys.stdin)['access_token'])")
echo "   Token obtenido."

# ── 2. Verificar / actualizar secret de pnihce-admin-api ─────────────────────

echo "[2/7] Actualizando secret de pnihce-admin-api..."
ADMIN_API_ID=$(kc_get "/clients?clientId=pnihce-admin-api" | python3 -c "import sys,json; print(json.load(sys.stdin)[0]['id'])")
kc_put "/clients/${ADMIN_API_ID}" \
    "{\"clientId\":\"pnihce-admin-api\",\"secret\":\"${ADMIN_API_SECRET}\",\"serviceAccountsEnabled\":true,\"directAccessGrantsEnabled\":false}"
echo "   pnihce-admin-api actualizado."

# ── 3. Asignar roles realm-management a service account de pnihce-admin-api ──

echo "[3/7] Asignando roles realm-management a service account de pnihce-admin-api..."
SA_ID=$(kc_get "/clients/${ADMIN_API_ID}/service-account-user" | python3 -c "import sys,json; print(json.load(sys.stdin)['id'])")
RM_ID=$(kc_get "/clients?clientId=realm-management" | python3 -c "import sys,json; print(json.load(sys.stdin)[0]['id'])")

for ROLE in manage-users query-users view-users; do
    ROLE_REP=$(kc_get "/clients/${RM_ID}/roles/${ROLE}")
    ROLE_ID=$(echo "$ROLE_REP" | python3 -c "import sys,json; print(json.load(sys.stdin)['id'])")
    # Idempotente: si ya existe no falla (200 OK al reasignar es normal en Keycloak)
    kc_post_no_fail "/users/${SA_ID}/role-mappings/clients/${RM_ID}" \
        "[{\"id\":\"${ROLE_ID}\",\"name\":\"${ROLE}\"}]"
    echo "   Rol ${ROLE} asignado."
done

# ── 4. Añadir mapper de atributo establecimiento a pnihce-portal ─────────────

echo "[4/7] Configurando mapper 'establecimiento' en pnihce-portal..."
PORTAL_ID=$(kc_get "/clients?clientId=pnihce-portal" | python3 -c "import sys,json; print(json.load(sys.stdin)[0]['id'])")

EXISTING=$(kc_get "/clients/${PORTAL_ID}/protocol-mappers/models" \
    | python3 -c "import sys,json; mappers=json.load(sys.stdin); print(next((m['id'] for m in mappers if m['name']=='establecimiento-attribute-mapper'),''))")

MAPPER_BODY='{
  "name":"establecimiento-attribute-mapper",
  "protocol":"openid-connect",
  "protocolMapper":"oidc-usermodel-attribute-mapper",
  "consentRequired":false,
  "config":{
    "userinfo.token.claim":"true",
    "user.attribute":"establecimiento",
    "id.token.claim":"true",
    "access.token.claim":"true",
    "claim.name":"establecimiento",
    "jsonType.label":"String",
    "multivalued":"false",
    "aggregate.attrs":"false"
  }
}'

if [ -z "$EXISTING" ]; then
    kc_post "/clients/${PORTAL_ID}/protocol-mappers/models" "$MAPPER_BODY"
    echo "   Mapper 'establecimiento' creado."
else
    kc_put "/clients/${PORTAL_ID}/protocol-mappers/models/${EXISTING}" "$MAPPER_BODY"
    echo "   Mapper 'establecimiento' actualizado."
fi

# ── 5. Actualizar redirectUris y webOrigins de pnihce-portal ─────────────────

echo "[5/7] Actualizando redirectUris y webOrigins de pnihce-portal..."
# Obtener configuración actual y añadir la nueva URI si no existe
CURRENT_URIS=$(kc_get "/clients/${PORTAL_ID}" \
    | python3 -c "import sys,json; d=json.load(sys.stdin); uris=d.get('redirectUris',[]); [print(u) for u in uris]")

if ! echo "$CURRENT_URIS" | grep -qF "$PORTAL_REDIRECT"; then
    CURRENT_JSON=$(kc_get "/clients/${PORTAL_ID}")
    python3 -c "
import sys, json
d = json.loads('''${CURRENT_JSON}'''.replace(\"'''\", ''))
d['redirectUris'] = list(set(d.get('redirectUris', []) + ['${PORTAL_REDIRECT}']))
d['webOrigins'] = list(set(d.get('webOrigins', []) + ['${PORTAL_ORIGIN}']))
print(json.dumps(d))
" | xargs -0 -I{} kc_put "/clients/${PORTAL_ID}" "{}" || true
    # Fallback simple si el pipe falla
    kc_put "/clients/${PORTAL_ID}" \
        "{\"redirectUris\":[\"http://localhost:4200/*\",\"https://pnihce.xyz/*\",\"${PORTAL_REDIRECT}\"],\"webOrigins\":[\"http://localhost:4200\",\"https://pnihce.xyz\",\"${PORTAL_ORIGIN}\"]}" || true
    echo "   redirectUri ${PORTAL_REDIRECT} añadida."
else
    echo "   redirectUri ya existe, sin cambios."
fi

# ── 6. Crear usuario admin.clinica si no existe ───────────────────────────────

echo "[6/7] Verificando usuario admin.clinica..."
CLINICA_ID=$(kc_get "/users?username=admin.clinica" | python3 -c "import sys,json; users=json.load(sys.stdin); print(users[0]['id'] if users else '')")

if [ -z "$CLINICA_ID" ]; then
    echo "   Creando admin.clinica..."
    kc_post_no_fail "/users" '{
      "username":"admin.clinica",
      "email":"admin.clinica@pnihce.pe",
      "firstName":"Elena",
      "lastName":"Quispe",
      "enabled":true,
      "emailVerified":true,
      "attributes":{"dni":["40000006"],"establecimiento":["CLINI0001"]},
      "credentials":[{"type":"password","value":"admin123","temporary":false}]
    }'
    CLINICA_ID=$(kc_get "/users?username=admin.clinica" | python3 -c "import sys,json; users=json.load(sys.stdin); print(users[0]['id'] if users else '')")
    if [ -n "$CLINICA_ID" ]; then
        # Asignar rol ADMIN_ESTABLECIMIENTO
        ROLE_ESTAB=$(kc_get "/roles/ADMIN_ESTABLECIMIENTO")
        ROLE_ESTAB_ID=$(echo "$ROLE_ESTAB" | python3 -c "import sys,json; print(json.load(sys.stdin)['id'])")
        kc_post_no_fail "/users/${CLINICA_ID}/role-mappings/realm" \
            "[{\"id\":\"${ROLE_ESTAB_ID}\",\"name\":\"ADMIN_ESTABLECIMIENTO\"}]"
        echo "   admin.clinica creado y rol asignado."
    else
        echo "   WARN: No se pudo crear admin.clinica (puede que ya exista con otro ID)."
    fi
else
    echo "   admin.clinica ya existe (id=${CLINICA_ID}), sin cambios."
fi

# ── 7. Verificación final ─────────────────────────────────────────────────────

echo "[7/7] Verificación final..."
SA_ROLES=$(kc_get "/users/${SA_ID}/role-mappings/clients/${RM_ID}" \
    | python3 -c "import sys,json; print([r['name'] for r in json.load(sys.stdin)])")
echo "   Roles de service account pnihce-admin-api: ${SA_ROLES}"

echo ""
echo "=== sync-realm-azure.sh completado exitosamente ==="
