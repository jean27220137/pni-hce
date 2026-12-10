#!/usr/bin/env bash
# Script de despliegue a Azure Container Apps.
# Uso:
#   deploy-azure.sh <componente> <tag>
#
# <componente> es uno de:
#   mpi | audit | consent | gateway         (microservicios Java)
#   sim-reniec | sim-cmp | sim-posta | sim-clinica (simuladores)
#   frontend                                 (Angular + nginx)
#
# <tag> es el tag a usar para la imagen (típicamente el SHA corto del commit).
#
# Requiere en el entorno:
#   AZURE_SP_APP_ID       - appId del Service Principal
#   AZURE_SP_PASSWORD     - password/secret del SP
#   AZURE_TENANT_ID       - tenant
#   AZURE_SUBSCRIPTION_ID - subscription
#   ACR_NAME              - nombre del registry (p. ej. acrpnihce9890)
#   RG_NAME               - resource group (p. ej. rg-pnihce)
set -euo pipefail

COMPONENTE="${1:?debe indicar componente}"
TAG="${2:?debe indicar tag}"
: "${AZURE_SP_APP_ID:?falta AZURE_SP_APP_ID}"
: "${AZURE_SP_PASSWORD:?falta AZURE_SP_PASSWORD}"
: "${AZURE_TENANT_ID:?falta AZURE_TENANT_ID}"
: "${AZURE_SUBSCRIPTION_ID:?falta AZURE_SUBSCRIPTION_ID}"
: "${ACR_NAME:?falta ACR_NAME}"
: "${RG_NAME:?falta RG_NAME}"

# Mapea componente → (ruta al Dockerfile context) y (nombre del Container App)
case "$COMPONENTE" in
  mpi)         CONTEXT="services/mpi";          APP="mpi" ;;
  audit)       CONTEXT="services/audit";        APP="audit" ;;
  consent)     CONTEXT="services/consent";      APP="consent" ;;
  gateway)     CONTEXT="services/gateway";      APP="gateway" ;;
  sim-reniec)  CONTEXT="simulators/reniec";     APP="sim-reniec" ;;
  sim-cmp)     CONTEXT="simulators/cmp";        APP="sim-cmp" ;;
  sim-posta)   CONTEXT="simulators/posta";      APP="sim-posta" ;;
  sim-clinica) CONTEXT="simulators/clinica";    APP="sim-clinica" ;;
  frontend)    CONTEXT="frontend";              APP="frontend" ;;
  *)
    echo "Componente desconocido: $COMPONENTE" >&2
    exit 2
    ;;
esac

IMAGEN="${ACR_NAME}.azurecr.io/${COMPONENTE}:${TAG}"

echo "==> [1/5] az login (SP)"
az login --service-principal \
  --username "$AZURE_SP_APP_ID" \
  --password "$AZURE_SP_PASSWORD" \
  --tenant "$AZURE_TENANT_ID" \
  --output none
az account set --subscription "$AZURE_SUBSCRIPTION_ID"

echo "==> [2/5] Build de imagen $IMAGEN desde $CONTEXT"
# Java (services/simulators): el Dockerfile espera target/*.jar.
# Si no existe (caso raro, p. ej. módulo no tocado por mvn verify), lo compilamos aquí.
if [[ "$CONTEXT" == services/* || "$CONTEXT" == simulators/* ]]; then
  if ! ls "$CONTEXT"/target/*.jar >/dev/null 2>&1; then
    echo "   (no hay jar previo, ejecutando mvn package)"
    (cd "$CONTEXT" && mvn -B -ntp -DskipTests package)
  fi
fi
# Frontend: el Dockerfile tiene build stage multi-stage (node → nginx), así que si
# dist/ no existe no hay problema — el COPY --from=build se encarga. Solo cuidamos
# que node_modules exista en el contexto si corrimos npm fuera (en el pipeline Jenkins).
docker build -t "$IMAGEN" "$CONTEXT"

echo "==> [3/5] Login al ACR"
az acr login --name "$ACR_NAME"

echo "==> [4/5] Push de $IMAGEN"
docker push "$IMAGEN"

echo "==> [5/5] az containerapp update → $APP (--no-wait)"
# IMPORTANTE: solo se actualiza la imagen. NO se tocan --min-replicas,
# --max-replicas ni --scale-rule-* para no pisar la configuración de
# autoescalado aplicada por infra/deploy/configure-scaling.sh (ADR-0013).
# --no-wait: submit del PATCH y volvemos. Azure procesa async; evita que un
# problema transitorio de DNS/red del cliente rompa el pipeline por un polling
# que no agrega valor (el resultado se verifica después en el Portal / Monitor).
az containerapp update \
  --name "$APP" \
  --resource-group "$RG_NAME" \
  --image "$IMAGEN" \
  --no-wait \
  --output none
echo "OK: $APP update enviado a Azure (se procesa en background)"
