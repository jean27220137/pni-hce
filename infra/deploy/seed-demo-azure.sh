#!/usr/bin/env bash
# Semilla de demo idempotente para el entorno Azure.
# Registra consentimientos y vínculos MPI vía Gateway para todos los pacientes del guion.
#
# Variables de entorno requeridas:
#   ADMIN_PASSWORD  — contraseña del usuario admin en Keycloak (realm pni-hce)
#
# Variables opcionales (con defaults apuntando al entorno Azure actual):
#   GATEWAY_URL     — base URL del Gateway
#   KEYCLOAK_URL    — base URL de Keycloak
#   ADMIN_USER      — usuario con rol ADMIN_PLATAFORMA (default: admin)
#   KC_REALM        — realm de Keycloak (default: pni-hce)
#   KC_CLIENT_ID    — client_id para password grant (default: pnihce-portal)
set -euo pipefail

GATEWAY_URL="${GATEWAY_URL:-https://gateway.orangesmoke-13750eaa.brazilsouth.azurecontainerapps.io}"
KEYCLOAK_URL="${KEYCLOAK_URL:-https://keycloak.orangesmoke-13750eaa.brazilsouth.azurecontainerapps.io}"
ADMIN_USER="${ADMIN_USER:-admin}"
KC_REALM="${KC_REALM:-pni-hce}"
KC_CLIENT_ID="${KC_CLIENT_ID:-pnihce-portal}"
: "${ADMIN_PASSWORD:?Falta ADMIN_PASSWORD}"

# FHIRBase URLs de simuladores en Azure Container Apps
FHIR_POSTA="http://sim-posta/fhir"
FHIR_CLINICA="http://sim-clinica/fhir"

echo "==> Obteniendo token de Keycloak para $ADMIN_USER"
TOKEN=$(curl -sf \
  "$KEYCLOAK_URL/realms/$KC_REALM/protocol/openid-connect/token" \
  -d "grant_type=password" \
  -d "client_id=$KC_CLIENT_ID" \
  -d "username=$ADMIN_USER" \
  -d "password=$ADMIN_PASSWORD" \
  | python3 -c "import sys,json; print(json.load(sys.stdin)['access_token'])")
echo "   OK — token obtenido"

# ── Función helpers ────────────────────────────────────────────────────────────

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

vinculo() {
  local DNI="$1" RENIPRESS="$2" ID_LOCAL="$3" FECHA="$4"
  local STATUS
  STATUS=$(curl -sf -o /dev/null -w "%{http_code}" \
    -X PUT "$GATEWAY_URL/api/v1/mpi/vinculos" \
    -H "Authorization: Bearer $TOKEN" \
    -H "Content-Type: application/json" \
    -d "{\"dni\":\"$DNI\",\"codigoRenipress\":\"$RENIPRESS\",\"idLocal\":\"$ID_LOCAL\",\"fechaAtencion\":\"$FECHA\"}")
  echo "   vínculo $DNI@$RENIPRESS ($ID_LOCAL) : HTTP $STATUS"
}

fhir_check() {
  local ID_LOCAL="$1" BASE_URL="$2"
  local STATUS
  STATUS=$(curl -sf -o /dev/null -w "%{http_code}" \
    "$GATEWAY_URL/api/v1/fhir-proxy?base=$(python3 -c "import urllib.parse; print(urllib.parse.quote('$BASE_URL'))")&id=$ID_LOCAL" \
    -H "Authorization: Bearer $TOKEN" 2>/dev/null || echo "N/A")
  echo "   FHIR check $ID_LOCAL : $STATUS"
}

# ── Consentimientos ────────────────────────────────────────────────────────────
echo ""
echo "==> Registrando consentimientos demo"
consent "71234567" "GRANTED" "Semilla demo — paciente principal Juan Pérez Flores"
consent "45678901" "GRANTED" "Semilla demo — María Torres Quispe"
consent "48900123" "GRANTED" "Semilla demo — Rosa Medina Huamán"
consent "70111222" "REVOKED"  "Semilla demo — Lucía Ayala Sánchez (revocado para demo paso 2)"
consent "72345678" "GRANTED" "Semilla demo — Carlos Flores Quispe"
consent "73456789" "GRANTED" "Semilla demo — Ana Medina Palomino"
consent "74567890" "GRANTED" "Semilla demo — Raúl Palomino Ccente"
consent "75678901" "GRANTED" "Semilla demo — Luis Cárdenas Sulca"
consent "76789012" "GRANTED" "Semilla demo — Sofía Huanca Ríos"

# ── Vínculos MPI ───────────────────────────────────────────────────────────────
# Uso: vinculo DNI RENIPRESS ID_LOCAL FECHA_ULTIMA_ATENCION
# Idempotente: ON CONFLICT DO UPDATE en la DB MPI
echo ""
echo "==> Registrando vínculos MPI"

# 71234567 — Juan Pérez Flores — Posta + Clínica
vinculo "71234567" "POSTA0001" "POSTA-HC-000981" "2026-10-05"
vinculo "71234567" "CLINI0001" "CLINI-HC-000101" "2026-09-15"

# 45678901 — María Torres Quispe — Posta (DM2)
vinculo "45678901" "POSTA0001" "POSTA-HC-000982" "2026-07-10"

# 48900123 — Rosa Medina Huamán — Clínica (parto)
vinculo "48900123" "CLINI0001" "CLINI-HC-000102" "2026-08-21"

# 70111222 — Lucía Ayala Sánchez — Posta (rinitis; consent REVOKED para demo)
vinculo "70111222" "POSTA0001" "POSTA-HC-000983" "2026-10-17"

# 72345678 — Carlos Flores Quispe — Posta (asma)
vinculo "72345678" "POSTA0001" "POSTA-HC-000984" "2026-08-15"

# 73456789 — Ana Medina Palomino — Posta (gestante)
vinculo "73456789" "POSTA0001" "POSTA-HC-000985" "2026-11-03"

# 74567890 — Raúl Palomino Ccente — Clínica (cardiopatía)
vinculo "74567890" "CLINI0001" "CLINI-HC-000103" "2026-10-20"

# 75678901 — Luis Cárdenas Sulca — Posta (EPOC)
vinculo "75678901" "POSTA0001" "POSTA-HC-000986" "2026-10-22"

# 76789012 — Sofía Huanca Ríos — Posta + Clínica (acné / extracción dental)
vinculo "76789012" "POSTA0001" "POSTA-HC-000987" "2026-11-08"
vinculo "76789012" "CLINI0001" "CLINI-HC-000104" "2026-11-12"

# ── Verificación de vínculos ───────────────────────────────────────────────────
echo ""
echo "==> Verificando vínculos MPI registrados"
for DNI in 71234567 45678901 48900123 70111222 72345678 73456789 74567890 75678901 76789012; do
  RESULT=$(curl -sf "$GATEWAY_URL/api/v1/mpi/pacientes/$DNI/establecimientos" \
    -H "Authorization: Bearer $TOKEN" 2>/dev/null || echo '{"establecimientos":[]}')
  COUNT=$(echo "$RESULT" | python3 -c "import sys,json; print(len(json.load(sys.stdin).get('establecimientos',[])))")
  IDS=$(echo "$RESULT" | python3 -c "
import sys,json
d=json.load(sys.stdin)
ids=[e.get('codigoRenipress','?') for e in d.get('establecimientos',[])]
print(','.join(ids) if ids else 'ninguno')
")
  echo "   $DNI : $COUNT vínculo(s) [$IDS]"
done

# ── Verificación FHIR directa en simuladores ───────────────────────────────────
echo ""
echo "==> Verificando FHIR summary en simuladores (vía gateway historia)"

GW="$GATEWAY_URL"
check_historia() {
  local DNI="$1" ESPERADOS="$2"
  local RESULT STATUS_COUNT
  RESULT=$(curl -sf "$GW/api/v1/pacientes/$DNI/historia" \
    -H "Authorization: Bearer $TOKEN" 2>/dev/null || echo '{"establecimientos":[]}')
  STATUS_COUNT=$(echo "$RESULT" | python3 -c "
import sys,json
d=json.load(sys.stdin)
ests=d.get('establecimientos',[])
ok=[e['codigoRenipress'] for e in ests if e.get('disponible')]
firma_ok=[e['codigoRenipress'] for e in ests if e.get('firma',{}).get('valida')]
print(str(len(ok))+' disponible(s): '+str(ok)+'  |  firma valida: '+str(firma_ok))
" 2>/dev/null || echo "ERROR")
  echo "   $DNI (esperados=$ESPERADOS): $STATUS_COUNT"
}

check_historia "71234567" "2"
check_historia "45678901" "1"
check_historia "48900123" "1"
check_historia "72345678" "1"
check_historia "76789012" "2"

echo ""
echo "==> Verificando /actuator/health del Gateway"
GW_HEALTH=$(curl -sf "$GATEWAY_URL/actuator/health" \
  | python3 -c "import sys,json; print(json.load(sys.stdin).get('status','?'))" 2>/dev/null || echo "ERROR")
echo "   Gateway health: $GW_HEALTH"

echo ""
echo "==> Seed completado."
