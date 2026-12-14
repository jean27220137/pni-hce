#!/usr/bin/env bash
# Semilla de demo idempotente para el entorno Azure.
# Registra consentimientos vía Gateway y verifica vínculos MPI.
#
# Variables de entorno requeridas:
#   ADMIN_PASSWORD  — contraseña del usuario admin.plataforma en Keycloak
#
# Variables opcionales (con defaults apuntando al entorno Azure actual):
#   GATEWAY_URL     — base URL del Gateway  (default: wrangler.toml GATEWAY_ORIGIN)
#   KEYCLOAK_URL    — base URL de Keycloak  (default: desde wrangler.toml KEYCLOAK_ORIGIN)
#   ADMIN_USER      — usuario con rol ADMIN_PLATAFORMA (default: admin.plataforma)
#   KC_REALM        — realm de Keycloak (default: pni-hce)
#   KC_CLIENT_ID    — client_id para password grant (default: pnihce-portal)
set -euo pipefail

GATEWAY_URL="${GATEWAY_URL:-https://gateway.orangesmoke-13750eaa.brazilsouth.azurecontainerapps.io}"
KEYCLOAK_URL="${KEYCLOAK_URL:-https://keycloak.orangesmoke-13750eaa.brazilsouth.azurecontainerapps.io}"
ADMIN_USER="${ADMIN_USER:-admin.plataforma}"
KC_REALM="${KC_REALM:-pni-hce}"
KC_CLIENT_ID="${KC_CLIENT_ID:-pnihce-portal}"
: "${ADMIN_PASSWORD:?Falta ADMIN_PASSWORD}"

echo "==> Obteniendo token de Keycloak para $ADMIN_USER"
TOKEN=$(curl -sf \
  "$KEYCLOAK_URL/realms/$KC_REALM/protocol/openid-connect/token" \
  -d "grant_type=password" \
  -d "client_id=$KC_CLIENT_ID" \
  -d "username=$ADMIN_USER" \
  -d "password=$ADMIN_PASSWORD" \
  | python3 -c "import sys,json; print(json.load(sys.stdin)['access_token'])")
echo "   OK — token obtenido"

consent() {
  local DNI="$1" ESTADO="$2" OBS="$3"
  local STATUS
  STATUS=$(curl -sf -o /dev/null -w "%{http_code}" \
    -X PUT "$GATEWAY_URL/api/v1/consent/pacientes/$DNI" \
    -H "Authorization: Bearer $TOKEN" \
    -H "Content-Type: application/json" \
    -d "{\"estado\":\"$ESTADO\",\"establecimientoOrigen\":\"POSTA0001\",\"observacion\":\"$OBS\"}")
  echo "   consent $DNI → $ESTADO : HTTP $STATUS"
}

echo "==> Registrando consentimientos demo"
consent "71234567" "GRANTED" "Semilla demo — paciente principal"
consent "45678901" "GRANTED" "Semilla demo"
consent "48900123" "GRANTED" "Semilla demo"
consent "70111222" "REVOKED" "Semilla demo — revocado"

echo "==> Verificando vínculos MPI para 71234567"
VINCULOS=$(curl -sf \
  "$GATEWAY_URL/api/v1/mpi/pacientes/71234567/establecimientos" \
  -H "Authorization: Bearer $TOKEN")
COUNT=$(echo "$VINCULOS" | python3 -c "import sys,json; d=json.load(sys.stdin); print(len(d.get('establecimientos',[])))")
echo "   Vínculos encontrados: $COUNT"
if [ "$COUNT" -lt 2 ]; then
  echo "   ADVERTENCIA: se esperaban >= 2 vínculos (POSTA0001 + CLINI0001)"
else
  echo "$VINCULOS" | python3 -c "
import sys,json
d=json.load(sys.stdin)
for e in d.get('establecimientos',[]):
    print('   ', e.get('codigoRenipress'), '->', e.get('fhirBaseUrl','?'))
"
fi

echo "==> Verificando /actuator/health del Gateway"
GW_HEALTH=$(curl -sf "$GATEWAY_URL/actuator/health" | python3 -c "import sys,json; print(json.load(sys.stdin).get('status','?'))" 2>/dev/null || echo "ERROR")
echo "   Gateway health: $GW_HEALTH"

echo ""
echo "==> Seed completado."
