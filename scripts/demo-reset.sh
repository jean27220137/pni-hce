#!/usr/bin/env bash
set -euo pipefail

cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."
project="${PNIHCE_DEMO_COMPOSE_PROJECT:-pni-hce-dev}"
case "$project" in
  pni-hce-dev|pni-hce-demo-*) ;;
  *) echo "Se requiere el proyecto Compose dev o un proyecto pni-hce-demo-*." >&2; exit 2 ;;
esac

clear_audit=false
case "${1:-}" in
  '') ;;
  --clear-audit) clear_audit=true ;;
  *) echo "Uso: bash scripts/demo-reset.sh [--clear-audit]" >&2; exit 2 ;;
esac
compose=(docker compose -p "$project" -f infra/docker-compose.dev.yml)
psql=( "${compose[@]}" exec -T postgres psql -X -v ON_ERROR_STOP=1 -U pnihce )
MSYS_NO_PATHCONV=1 "${compose[@]}" exec -T keycloak test -f /opt/keycloak/data/import/realm-pni-hce.json
"${compose[@]}" exec -T redis redis-cli ping
"${psql[@]}" -d mpi_db -Atc 'SELECT 1 FROM mpi.flyway_schema_history WHERE version = $$3$$ AND success' | grep -qx 1

# Usar el servicio en ejecución para calcular los HMAC e invalidar su caché.
token=$(curl -fsS 'http://localhost:8180/realms/pni-hce/protocol/openid-connect/token' \
  --data 'client_id=pnihce-portal&grant_type=password&username=admin.posta&password=admin123' |
  node -pe 'JSON.parse(require("node:fs").readFileSync(0,"utf8")).access_token')
[[ -n "$token" && "$token" != undefined ]]

# Guion original: 4 pacientes
for caso in '71234567 GRANTED POSTA0001' '71234567 GRANTED CLINI0001' \
            '45678901 GRANTED POSTA0001' \
            '48900123 GRANTED CLINI0001' \
            '70111222 REVOKED POSTA0001'; do
  read -r dni estado origen <<< "$caso"
  curl -fsS -o /dev/null -X PUT "http://localhost:8083/api/v1/consent/pacientes/$dni" \
    -H "Authorization: Bearer $token" -H 'Content-Type: application/json' \
    --data "{\"estado\":\"$estado\",\"establecimientoOrigen\":\"$origen\"}"
done

# Pacientes ampliados: 5 nuevos DNIs
for caso in '72345678 GRANTED POSTA0001' \
            '73456789 GRANTED POSTA0001' \
            '74567890 GRANTED CLINI0001' \
            '75678901 GRANTED POSTA0001' \
            '76789012 GRANTED POSTA0001' \
            '76789012 GRANTED CLINI0001'; do
  read -r dni estado origen <<< "$caso"
  curl -fsS -o /dev/null -X PUT "http://localhost:8083/api/v1/consent/pacientes/$dni" \
    -H "Authorization: Bearer $token" -H 'Content-Type: application/json' \
    --data "{\"estado\":\"$estado\",\"establecimientoOrigen\":\"$origen\"}"
done

# Solo vínculos sintéticos reservados para el guion. Mantiene las URL de cada adaptador.
{
  printf '%s\n' "DELETE FROM mpi.vinculo_paciente WHERE dni IN (\$\$71234567\$\$, \$\$45678901\$\$, \$\$48900123\$\$, \$\$70111222\$\$, \$\$72345678\$\$, \$\$73456789\$\$, \$\$74567890\$\$, \$\$75678901\$\$, \$\$76789012\$\$, \$\$60000002\$\$);"
  cat services/mpi/src/main/resources/db/migration/V2__datos_prueba.sql \
      services/mpi/src/main/resources/db/demo/V3__paciente_demo_revocado.sql \
      services/mpi/src/main/resources/db/migration/V3__pacientes_ampliados.sql
} | "${psql[@]}" -d mpi_db --single-transaction --file=-

"${compose[@]}" exec -T redis redis-cli DEL \
  mpi:dni:71234567 mpi:dni:45678901 mpi:dni:48900123 mpi:dni:70111222 \
  mpi:dni:72345678 mpi:dni:73456789 mpi:dni:74567890 mpi:dni:75678901 \
  mpi:dni:76789012 mpi:dni:60000001 mpi:dni:60000002

if "$clear_audit"; then
  "${psql[@]}" -d audit_db -c 'TRUNCATE TABLE audit.acceso'
fi
echo "Datos del guion restaurados (10 pacientes de demo)."
