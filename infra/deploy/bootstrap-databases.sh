#!/usr/bin/env bash
# Bootstrap de las databases de PNI-HCE en Azure Postgres Flexible Server.
#
# Patrón database-per-service (ver docs/adr/0012-database-per-service.md):
#   - mpi_db      → microservicio mpi
#   - audit_db    → microservicio audit
#   - consent_db  → microservicio consent
#   - keycloak    → IdP (ya existe desde ADR-0011)
#
# Idempotente: si una database ya existe, `az` responde con un 400 y seguimos.
#
# Uso:
#   ./bootstrap-databases.sh
#
# Requiere en el entorno (o az login previo con permisos sobre rg-pnihce):
#   AZURE_RG_NAME        (default: rg-pnihce)
#   AZURE_PG_SERVER_NAME (default: pg-pnihce)
set -euo pipefail

: "${AZURE_RG_NAME:=rg-pnihce}"
: "${AZURE_PG_SERVER_NAME:=pg-pnihce}"

DATABASES=("mpi_db" "audit_db" "consent_db")

echo "==> Bootstrap database-per-service en ${AZURE_PG_SERVER_NAME} (RG: ${AZURE_RG_NAME})"
for db in "${DATABASES[@]}"; do
  echo "   -> ${db}"
  if az postgres flexible-server db show \
       --resource-group "${AZURE_RG_NAME}" \
       --server-name "${AZURE_PG_SERVER_NAME}" \
       --database-name "${db}" >/dev/null 2>&1; then
    echo "      ya existe, no se crea"
  else
    az postgres flexible-server db create \
      --resource-group "${AZURE_RG_NAME}" \
      --server-name "${AZURE_PG_SERVER_NAME}" \
      --database-name "${db}" \
      --output none
    echo "      creada"
  fi
done

echo
echo "==> Databases listas. Flyway de cada microservicio aplicará migrations al arranque."
echo "    Recordá que las connection strings se setean como env vars del Container App:"
echo "      mpi       -> SPRING_DATASOURCE_URL=jdbc:postgresql://${AZURE_PG_SERVER_NAME}.postgres.database.azure.com:5432/mpi_db?sslmode=require"
echo "      audit     -> ...audit_db..."
echo "      consent   -> ...consent_db..."
