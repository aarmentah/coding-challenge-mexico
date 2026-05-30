#!/usr/bin/env bash
# Configura instancia WhatsApp en Evolution API: create → QR → webhook → verificación.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"

if [[ -f "${ROOT_DIR}/.env" ]]; then
  set -a
  # shellcheck disable=SC1091
  source "${ROOT_DIR}/.env"
  set +a
fi

EVOLUTION_API_KEY="${EVOLUTION_API_KEY:-CHANGE_ME_EVOLUTION_KEY}"
INSTANCE_NAME="${EVOLUTION_INSTANCE_NAME:-crypto-arbitrage}"
EVOLUTION_URL="${EVOLUTION_URL:-http://localhost:8080}"
WEBHOOK_URL="${WEBHOOK_URL:-http://whatsapp-approval-service:8086/webhook/evolution}"

echo "==> Evolution API setup"
echo "    URL:          ${EVOLUTION_URL}"
echo "    Instance:     ${INSTANCE_NAME}"
echo "    Webhook:      ${WEBHOOK_URL}"
echo "    API Key:      ${EVOLUTION_API_KEY:0:8}..."
echo ""

require_jq() {
  if ! command -v jq &>/dev/null; then
    echo "WARN: jq no instalado; respuestas JSON sin formatear."
    JQ="cat"
  else
    JQ="jq ."
  fi
}
require_jq

api() {
  local method="$1"
  local path="$2"
  local data="${3:-}"
  if [[ -n "${data}" ]]; then
    curl -sS -X "${method}" "${EVOLUTION_URL}${path}" \
      -H "Content-Type: application/json" \
      -H "apikey: ${EVOLUTION_API_KEY}" \
      -d "${data}"
  else
    curl -sS -X "${method}" "${EVOLUTION_URL}${path}" \
      -H "apikey: ${EVOLUTION_API_KEY}"
  fi
}

echo "==> 1/4 Crear instancia (ignora error si ya existe)"
CREATE_PAYLOAD=$(cat <<EOF
{
  "instanceName": "${INSTANCE_NAME}",
  "integration": "WHATSAPP-BAILEYS",
  "qrcode": true
}
EOF
)
api POST "/instance/create" "${CREATE_PAYLOAD}" | eval "${JQ}" || true
echo ""

echo "==> 2/4 Obtener QR — escanea con WhatsApp (Dispositivos vinculados)"
echo "    Respuesta (busca base64 o pairingCode según versión):"
api GET "/instance/connect/${INSTANCE_NAME}" | eval "${JQ}"
echo ""

echo "==> 3/4 Configurar webhook hacia whatsapp-approval-service"
WEBHOOK_PAYLOAD=$(cat <<EOF
{
  "webhook": {
    "enabled": true,
    "url": "${WEBHOOK_URL}",
    "webhookByEvents": false,
    "events": ["MESSAGES_UPSERT"]
  }
}
EOF
)
api POST "/webhook/set/${INSTANCE_NAME}" "${WEBHOOK_PAYLOAD}" | eval "${JQ}"
echo ""

echo "==> 4/4 Verificar estado"
echo "--- connectionState ---"
api GET "/instance/connectionState/${INSTANCE_NAME}" | eval "${JQ}"
echo ""
echo "--- webhook ---"
api GET "/webhook/find/${INSTANCE_NAME}" | eval "${JQ}"
echo ""

echo "==> Listo."
echo ""
echo "Recuerda configurar en .env:"
echo "  APPROVAL_AUTHORIZED_PHONE=<teléfono E.164 sin +>"
echo ""
echo "Validar approval service:"
echo "  curl -s http://localhost:8086/approval/health | jq"
