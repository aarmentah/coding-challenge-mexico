#!/usr/bin/env bash
# Muestra el QR de WhatsApp en el navegador (no escanear el ASCII de los logs de Docker).
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
OUTPUT="${ROOT_DIR}/whatsapp-qr.html"

if [[ -f "${ROOT_DIR}/.env" ]]; then
  set -a
  # shellcheck disable=SC1091
  source "${ROOT_DIR}/.env"
  set +a
fi

EVOLUTION_API_KEY="${EVOLUTION_API_KEY:-CHANGE_ME_EVOLUTION_KEY}"
INSTANCE_NAME="${EVOLUTION_INSTANCE_NAME:-crypto-arbitrage}"
EVOLUTION_URL="${EVOLUTION_URL:-http://localhost:8080}"
PHONE="${APPROVAL_AUTHORIZED_PHONE:-}"

echo "==> Obteniendo QR / código de emparejamiento..."
echo "    Instancia: ${INSTANCE_NAME}"
echo "    Teléfono:  ${PHONE}"

RESPONSE=$(curl -s "${EVOLUTION_URL}/instance/connect/${INSTANCE_NAME}?number=${PHONE}" \
  -H "apikey: ${EVOLUTION_API_KEY}")

PAIRING=$(echo "${RESPONSE}" | python3 -c "import sys,json; d=json.load(sys.stdin); print(d.get('pairingCode') or '')" 2>/dev/null || true)
BASE64=$(echo "${RESPONSE}" | python3 -c "import sys,json; d=json.load(sys.stdin); print(d.get('base64') or '')" 2>/dev/null || true)

if [[ -z "${BASE64}" && -z "${PAIRING}" ]]; then
  echo "ERROR: No se obtuvo QR. ¿Instancia creada?"
  echo "${RESPONSE}" | head -c 500
  exit 1
fi

cat > "${OUTPUT}" <<EOF
<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8">
  <title>WhatsApp QR — crypto-arbitrage</title>
  <style>
    body { font-family: system-ui, sans-serif; max-width: 520px; margin: 2rem auto; padding: 1rem; text-align: center; }
    img { max-width: 100%; border: 1px solid #ddd; border-radius: 8px; }
    .code { font-size: 2rem; letter-spacing: 0.3em; font-weight: bold; margin: 1.5rem 0; }
    ol { text-align: left; line-height: 1.6; }
    button { margin-top: 1rem; padding: 0.5rem 1rem; cursor: pointer; }
  </style>
</head>
<body>
  <h1>Vincular WhatsApp</h1>
  <p><strong>Instancia:</strong> ${INSTANCE_NAME}</p>
EOF

if [[ -n "${PAIRING}" && "${PAIRING}" != "None" ]]; then
  cat >> "${OUTPUT}" <<EOF
  <h2>Opción A — Código de emparejamiento</h2>
  <p class="code">${PAIRING}</p>
  <ol>
    <li>Abre WhatsApp en tu celular <strong>${PHONE}</strong></li>
    <li>Menú ⋮ → <strong>Dispositivos vinculados</strong></li>
    <li><strong>Vincular un dispositivo</strong> → <strong>Vincular con número de teléfono</strong></li>
    <li>Ingresa el código de arriba</li>
  </ol>
  <hr>
EOF
fi

if [[ -n "${BASE64}" ]]; then
  cat >> "${OUTPUT}" <<EOF
  <h2>Opción B — Escanear QR</h2>
  <p>Escanea en los próximos <strong>60 segundos</strong> (el QR expira).</p>
  <img src="${BASE64}" alt="WhatsApp QR Code">
  <ol>
    <li>WhatsApp → <strong>Dispositivos vinculados</strong> → <strong>Vincular dispositivo</strong></li>
    <li>Escanea este QR (no el ASCII de la terminal Docker)</li>
  </ol>
EOF
fi

cat >> "${OUTPUT}" <<'EOF'
  <button onclick="location.reload()">Refrescar QR</button>
  <p><small>Si falla: desvincula dispositivos viejos en WhatsApp (máx. 4) y vuelve a intentar.</small></p>
</body>
</html>
EOF

echo "==> QR guardado en: ${OUTPUT}"
if command -v open &>/dev/null; then
  open "${OUTPUT}"
elif command -v xdg-open &>/dev/null; then
  xdg-open "${OUTPUT}"
else
  echo "    Abre manualmente: file://${OUTPUT}"
fi

if [[ -n "${PAIRING}" && "${PAIRING}" != "None" ]]; then
  echo "==> Código de emparejamiento: ${PAIRING}"
fi

echo ""
echo "Verificar conexión:"
echo "  curl -s http://localhost:8080/instance/connectionState/crypto-arbitrage -H \"apikey: \${EVOLUTION_API_KEY}\" | jq"
