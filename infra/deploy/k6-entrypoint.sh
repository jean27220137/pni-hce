#!/bin/sh
# Entrypoint para la imagen k6-pnihce en ACI.
# Ejecuta el script indicado por SCRIPT_NAME y vuelca el JSON a stdout
# entre marcadores para que k6-azure.sh pueda extraerlo con az container logs.
set -e

SCRIPT="${SCRIPT_NAME:-mpi-load-test.js}"
SCENARIO="${SCENARIO:-load}"

echo "==> k6 iniciando: $SCRIPT (escenario=$SCENARIO)"
mkdir -p /home/k6/tests/load/results /home/k6/tests/load/data
touch /tmp/.anchor_before_run

k6 run \
  --env PROFILE=prod \
  --env GATEWAY_URL="${GATEWAY_URL:-}" \
  --env MPI_URL="${GATEWAY_URL:-}" \
  --env KC_URL="${KC_URL:-}" \
  --env KC_USER="${KC_USER:-}" \
  --env KC_PASS="${KC_PASS:-}" \
  --env SCENARIO="$SCENARIO" \
  "/home/k6/tests/load/$SCRIPT" || true

echo ""
echo "===K6_JSON_START==="
find /home/k6/tests/load/results -name "*.json" -newer /tmp/.anchor_before_run 2>/dev/null \
  | head -1 | xargs -r cat 2>/dev/null || echo "{}"
echo "===K6_JSON_END==="
