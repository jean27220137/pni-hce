#!/usr/bin/env bash
# k6-azure.sh — Ejecuta las pruebas de carga k6 desde Azure Container Instances
# en la misma región (brazilsouth) que el gateway, eliminando la latencia WAN.
#
# Variables de entorno requeridas:
#   KC_PASS   — contraseña del usuario KC_USER en Keycloak
#
# Variables opcionales:
#   KC_USER   — usuario k6 en Keycloak (default: dr.perez)
#   GATEWAY_URL, KC_URL — URLs del entorno Azure (defaults: orangesmoke-...)
#   SCENARIO  — escenario k6: load | stress | spike (default: load)
set -euo pipefail

# ── Configuración ──────────────────────────────────────────────────────────────
ACR="acrpnihce9890.azurecr.io"
RG="rg-pnihce"
LOCATION="brazilsouth"
IMAGE="$ACR/k6-pnihce:latest"
GATEWAY_URL="${GATEWAY_URL:-https://gateway.orangesmoke-13750eaa.brazilsouth.azurecontainerapps.io}"
KC_URL="${KC_URL:-https://keycloak.orangesmoke-13750eaa.brazilsouth.azurecontainerapps.io}"
KC_USER="${KC_USER:-dr.perez}"
: "${KC_PASS:?Falta KC_PASS}"
SCENARIO="${SCENARIO:-load}"
TODAY=$(date +%Y-%m-%d)
RESULTS_DIR="tests/load/results/azure"
REPO_ROOT="$(cd "$(dirname "$0")/../.." && pwd)"

mkdir -p "$REPO_ROOT/$RESULTS_DIR"

# ── 1. Build y push imagen k6 ──────────────────────────────────────────────────
echo "==> [1/5] Construyendo imagen k6-pnihce..."
az acr login --name acrpnihce9890 -o none 2>/dev/null || true
docker build -f "$REPO_ROOT/infra/deploy/k6.Dockerfile" \
  -t "$IMAGE" "$REPO_ROOT" -q
docker push "$IMAGE" 2>&1 | tail -3
ACR_USER=$(az acr credential show --name acrpnihce9890 --query username -o tsv 2>/dev/null)
ACR_PASS=$(az acr credential show --name acrpnihce9890 --query passwords[0].value -o tsv 2>/dev/null)
echo "   OK: $IMAGE"

# ── 2. Leer contadores MPI antes ───────────────────────────────────────────────
echo ""
echo "==> [2/5] Contadores MPI antes de las pruebas..."

mpi_metric() {
  local metric=$1
  az containerapp exec --name mpi --resource-group "$RG" \
    --command "wget -qO- http://localhost:8081/actuator/metrics/$metric" \
    2>/dev/null \
  | grep -v "^INFO\|^WARNING\|^Use ctrl\|^Connecting\|^Successfully" \
  | python3 -c "
import sys, json, re
text = sys.stdin.read()
m = re.search(r'\{.*?\}', text, re.DOTALL)
if m:
    try:
        d = json.loads(m.group())
        for meas in d.get('measurements', []):
            if meas.get('statistic') == 'COUNT':
                print(int(meas.get('value', 0)))
                sys.exit(0)
    except: pass
print(0)
" 2>/dev/null || echo "0"
}

HIT_ANTES=$(mpi_metric "mpi.cache.hit")
MISS_ANTES=$(mpi_metric "mpi.cache.miss")
echo "   mpi.cache.hit  = $HIT_ANTES"
echo "   mpi.cache.miss = $MISS_ANTES"

# ── 3. Ejecutar pruebas en ACI ─────────────────────────────────────────────────
echo ""
echo "==> [3/5] Ejecutando pruebas k6 en ACI (brazilsouth)..."

run_k6() {
  local script=$1 label=$2
  # Nombre de container group: solo alfanumérico y guiones, max 63 chars
  local cg="k6-pnihce-${label}"
  local result_file="$REPO_ROOT/$RESULTS_DIR/${label}-${TODAY}.json"

  echo ""
  echo "   --- $script ($SCENARIO) ---"

  # Crear container group
  # Eliminar group previo si existe (reutilización del mismo nombre)
  az container delete --name "$cg" --resource-group "$RG" --yes -o none 2>/dev/null || true
  sleep 5

  az container create \
    --name "$cg" \
    --resource-group "$RG" \
    --location "$LOCATION" \
    --image "$IMAGE" \
    --registry-login-server "$ACR" \
    --registry-username "$ACR_USER" \
    --registry-password "$ACR_PASS" \
    --environment-variables \
        SCRIPT_NAME="$script" \
        GATEWAY_URL="$GATEWAY_URL" \
        KC_URL="$KC_URL" \
        KC_USER="$KC_USER" \
        SCENARIO="$SCENARIO" \
    --secure-environment-variables KC_PASS="$KC_PASS" \
    --restart-policy Never \
    --cpu 2 --memory 4 \
    --os-type Linux \
    -o none 2>/dev/null

  echo "   Esperando finalización (máx 15 min)..."
  local start elapsed state
  start=$(date +%s)
  while true; do
    sleep 20
    state=$(az container show --name "$cg" --resource-group "$RG" \
      --query "containers[0].instanceView.currentState.state" -o tsv 2>/dev/null || echo "Unknown")
    elapsed=$(( $(date +%s) - start ))
    echo "   [${elapsed}s] Estado: $state"
    if [ "$state" = "Terminated" ]; then break; fi
    if [ "$elapsed" -ge 900 ]; then
      echo "   TIMEOUT — capturando logs parciales."
      break
    fi
  done

  # Capturar logs y extraer JSON de handleSummary
  local logs json_out
  logs=$(az container logs --name "$cg" --resource-group "$RG" 2>/dev/null || echo "")

  json_out=$(echo "$logs" | python3 -c "
import sys, re
text = sys.stdin.read()
m = re.search(r'===K6_JSON_START===\n(.*?)\n===K6_JSON_END===', text, re.DOTALL)
if m:
    content = m.group(1).strip()
    if content and content != '{}':
        print(content)
        sys.exit(0)
print('{}')
" 2>/dev/null || echo "{}")

  echo "$json_out" > "$result_file"
  echo "   Resultado: $result_file"

  # Eliminar container group
  az container delete --name "$cg" --resource-group "$RG" --yes -o none 2>/dev/null
  echo "   Container group '$cg' eliminado."
}

run_k6 "mpi-load-test.js"      "mpi-load"
run_k6 "cache-comparison.js"   "cache-comparison"
run_k6 "historia-load-test.js" "historia-load"

# ── 4. Leer contadores MPI después ────────────────────────────────────────────
echo ""
echo "==> [4/5] Contadores MPI después de las pruebas..."
HIT_DESPUES=$(mpi_metric "mpi.cache.hit")
MISS_DESPUES=$(mpi_metric "mpi.cache.miss")
echo "   mpi.cache.hit  = $HIT_DESPUES"
echo "   mpi.cache.miss = $MISS_DESPUES"

# ── 5. Tabla de resultados ─────────────────────────────────────────────────────
echo ""
echo "==> [5/5] Generando tabla de resultados..."

python3 - "$REPO_ROOT/$RESULTS_DIR" "$TODAY" \
         "$HIT_ANTES" "$MISS_ANTES" "$HIT_DESPUES" "$MISS_DESPUES" <<'PYEOF'
import sys, json, os, glob

results_dir, today, hit_a, miss_a, hit_d, miss_d = sys.argv[1:]
hit_a, miss_a, hit_d, miss_d = int(hit_a), int(miss_a), int(hit_d), int(miss_d)

def load(label):
    path = os.path.join(results_dir, f"{label}-{today}.json")
    try:
        with open(path) as f:
            return json.load(f)
    except Exception:
        return {}

def v(data, metric, stat='p(95)'):
    try:
        val = data['metrics'][metric]['values'][stat]
        return f"{val:.1f}" if isinstance(val, float) else str(val)
    except Exception:
        return 'N/A'

def vus(data):
    try:
        return int(data['metrics']['vus_max']['values']['max'])
    except Exception:
        return 'N/A'

def err(data):
    try:
        rate = data['metrics']['error_rate']['values']['rate']
        return f"{rate*100:.2f}%"
    except Exception:
        return 'N/A'

mpi   = load('mpi-load')
cache = load('cache-comparison')
hist  = load('historia-load')

# Métricas MPI: usa latency_db_ms/latency_cache_ms si hay datos, si no http_req_duration
mpi_p95_cache = v(mpi, 'latency_cache_ms') if mpi.get('metrics', {}).get('latency_cache_ms') else 'N/A'
mpi_p95_db    = v(mpi, 'latency_db_ms')    if mpi.get('metrics', {}).get('latency_db_ms')    else 'N/A'
mpi_p95       = v(mpi, 'http_req_duration')
mpi_med       = v(mpi, 'http_req_duration', 'med')

cache_hit_p95  = v(cache, 'cache_hit_p95_ms')
cache_hit_med  = v(cache, 'cache_hit_p95_ms', 'med')
cache_miss_p95 = v(cache, 'cache_miss_p95_ms')
cache_miss_med = v(cache, 'cache_miss_p95_ms', 'med')

hist_p95 = v(hist, 'latency_historia_ms') if hist.get('metrics', {}).get('latency_historia_ms') else v(hist, 'http_req_duration')
hist_med = v(hist, 'http_req_duration', 'med')

hit_delta  = hit_d  - hit_a
miss_delta = miss_d - miss_a
total      = hit_delta + miss_delta
hit_rate   = (hit_delta / total * 100) if total > 0 else 0.0

W = 76
print()
print("=" * W)
print(f"  RESULTADOS PRUEBAS K6 — Azure Container Instances (brazilsouth) — {today}")
print("=" * W)
print(f"  {'Prueba / Grupo':<32} {'VUs':>5}  {'p95 (ms)':>10}  {'med (ms)':>10}  {'errores':>9}")
print("-" * W)
print(f"  {'mpi-load-test  (global)':<32} {str(vus(mpi)):>5}  {mpi_p95:>10}  {mpi_med:>10}  {err(mpi):>9}")
print(f"    ↳ latencia cache (Redis)       {'—':>5}  {mpi_p95_cache:>10}  {'—':>10}  {'—':>9}")
print(f"    ↳ latencia DB (miss)           {'—':>5}  {mpi_p95_db:>10}  {'—':>10}  {'—':>9}")
print(f"  {'cache-comparison  hit':32} {'20':>5}  {cache_hit_p95:>10}  {cache_hit_med:>10}  {err(cache):>9}")
print(f"  {'cache-comparison  miss':32} {'20':>5}  {cache_miss_p95:>10}  {cache_miss_med:>10}  {'—':>9}")
print(f"  {'historia-load-test':32} {str(vus(hist)):>5}  {hist_p95:>10}  {hist_med:>10}  {err(hist):>9}")
print("=" * W)
print()
print(f"  Caché MPI (delta durante las pruebas completas):")
print(f"    Hits   : {hit_delta:>7}   (antes={hit_a}, después={hit_d})")
print(f"    Misses : {miss_delta:>7}   (antes={miss_a}, después={miss_d})")
print(f"    Total  : {total:>7}")
print(f"    Tasa de acierto (hit rate): {hit_rate:.1f}%")
print()
PYEOF

echo "Resultados JSON en: $REPO_ROOT/$RESULTS_DIR/"
echo "==> Listo."
