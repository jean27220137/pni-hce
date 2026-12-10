#!/usr/bin/env bash
# Configura el autoescalado HTTP en todos los Container Apps de PNI-HCE.
# Idempotente: ejecutar N veces produce el mismo resultado.
#
# Uso:
#   infra/deploy/configure-scaling.sh
#
# Requiere las mismas variables de entorno que deploy-azure.sh:
#   AZURE_SP_APP_ID, AZURE_SP_PASSWORD, AZURE_TENANT_ID,
#   AZURE_SUBSCRIPTION_ID, RG_NAME
#
# Decisión (ADR-0013): escalado por concurrencia HTTP con:
#   --min-replicas 1  → siempre al menos una instancia activa (evita cold start)
#   --max-replicas 5  → HikariCP dimensionado para 5 réplicas × 5 conex = 25 ≤ 107
#   --scale-rule-http-concurrency 30 → se añade réplica cuando >30 peticiones en cola
#   --cpu 0.5 --memory 1Gi → perfil B (512 vCPU, 1 GiB) de Azure Container Apps
set -euo pipefail

: "${AZURE_SP_APP_ID:?falta AZURE_SP_APP_ID}"
: "${AZURE_SP_PASSWORD:?falta AZURE_SP_PASSWORD}"
: "${AZURE_TENANT_ID:?falta AZURE_TENANT_ID}"
: "${AZURE_SUBSCRIPTION_ID:?falta AZURE_SUBSCRIPTION_ID}"
: "${RG_NAME:?falta RG_NAME}"

echo "==> az login (SP)"
az login --service-principal \
  --username "$AZURE_SP_APP_ID" \
  --password "$AZURE_SP_PASSWORD" \
  --tenant   "$AZURE_TENANT_ID" \
  --output none
az account set --subscription "$AZURE_SUBSCRIPTION_ID"

APPS=(mpi audit consent gateway)

for APP in "${APPS[@]}"; do
  echo "==> Configurando autoescalado para: $APP"
  az containerapp update \
    --name             "$APP" \
    --resource-group   "$RG_NAME" \
    --min-replicas     1 \
    --max-replicas     5 \
    --scale-rule-name  http-concurrency \
    --scale-rule-type  http \
    --scale-rule-http-concurrency 30 \
    --cpu              0.5 \
    --memory           1Gi \
    --output none
  echo "   OK: $APP configurado (min=1, max=5, concurrencia=30)"
done

echo ""
echo "Autoescalado configurado en ${#APPS[@]} Container Apps."
echo "Para verificar: az containerapp show --name <app> --resource-group $RG_NAME"
