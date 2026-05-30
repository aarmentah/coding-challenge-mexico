#!/usr/bin/env bash
# Puebla el dashboard con trades simulados y pending approvals (WhatsApp).
#
# Uso:
#   ./scripts/seed-demo-data.sh           # agrega datos sin borrar los existentes
#   ./scripts/seed-demo-data.sh --reset   # resetea simulación y luego siembra
#
# Requiere: docker compose up, curl, python3 (opcional jq para resumen).
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SIMULATOR_URL="${SIMULATOR_URL:-http://localhost:8084}"
APPROVAL_URL="${APPROVAL_URL:-http://localhost:8086}"
REDIS_CONTAINER="${REDIS_CONTAINER:-crypto-arbitrage-redis}"

RESET=false
TRADE_COUNT=4
PENDING_COUNT=2

usage() {
  cat <<EOF
Uso: $(basename "$0") [opciones]

Opciones:
  --reset          Resetea la simulación antes de sembrar datos
  --trades N       Número de trades demo a inyectar (default: ${TRADE_COUNT})
  --pending N      Número de pending approvals vía WhatsApp (default: ${PENDING_COUNT})
  -h, --help       Muestra esta ayuda

Variables de entorno:
  SIMULATOR_URL    Base URL del simulador (default: ${SIMULATOR_URL})
  APPROVAL_URL     Base URL de approval (default: ${APPROVAL_URL})
  REDIS_CONTAINER  Nombre del contenedor Redis (default: ${REDIS_CONTAINER})
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --reset) RESET=true; shift ;;
    --trades) TRADE_COUNT="$2"; shift 2 ;;
    --pending) PENDING_COUNT="$2"; shift 2 ;;
    -h|--help) usage; exit 0 ;;
    *) echo "Opción desconocida: $1" >&2; usage; exit 1 ;;
  esac
done

require_cmd() {
  if ! command -v "$1" &>/dev/null; then
    echo "ERROR: falta comando requerido: $1" >&2
    exit 1
  fi
}

require_cmd curl

check_service() {
  local name="$1"
  local url="$2"
  if ! curl -sf --max-time 5 "${url}" >/dev/null; then
    echo "ERROR: ${name} no responde en ${url}" >&2
    echo "       Levanta el stack: docker compose up -d" >&2
    exit 1
  fi
}

post_json() {
  local url="$1"
  local body="$2"
  curl -sf --max-time 15 -X POST "${url}" \
    -H "Content-Type: application/json" \
    -d "${body}"
}

inject_trade() {
  local label="$1"
  local body="$2"
  echo "==> Trade: ${label}"
  local response
  if ! response="$(post_json "${SIMULATOR_URL}/simulation/test/opportunity" "${body}")"; then
    echo "ERROR: falló inyección de trade (${label})" >&2
    exit 1
  fi
  if command -v python3 &>/dev/null; then
    echo "${response}" | python3 -c "
import sys, json
t = json.load(sys.stdin)
print(f\"    {t.get('status')} | netProfit={t.get('netProfit')} | {t.get('buyExchange')} -> {t.get('sellExchange')}\")
"
  else
    echo "    OK"
  fi
}

publish_pending_opportunity() {
  local opp_id="$1"
  local detected_at
  detected_at="$(date -u +%Y-%m-%dT%H:%M:%SZ)"

  local payload
  payload=$(cat <<EOF
{"id":"${opp_id}","buyExchange":"COINBASE","sellExchange":"BINANCE","baseSymbol":"BTC","buySymbol":"BTCUSD","sellSymbol":"BTCUSDT","buyPrice":73500.00,"sellPrice":73800.00,"volume":0.05,"grossProfit":15.00,"grossProfitPercent":0.4082,"buyFee":3.675,"sellFee":3.69,"totalFees":7.365,"netProfit":7.635,"netProfitPercent":0.2078,"detectedAt":"${detected_at}","status":"DETECTED"}
EOF
)

  if ! docker exec "${REDIS_CONTAINER}" redis-cli PUBLISH arbitrage.opportunity "${payload}" >/dev/null 2>&1; then
    echo "ERROR: no se pudo publicar en Redis (${REDIS_CONTAINER})" >&2
    exit 1
  fi
}

print_summary() {
  echo ""
  echo "==> Resumen dashboard"
  if command -v python3 &>/dev/null; then
    curl -sf "${SIMULATOR_URL}/simulation/dashboard" | python3 -c "
import sys, json
d = json.load(sys.stdin)
pnl = d.get('pnl', {})
summary = d.get('summary', {})
trades = d.get('lastTrades', [])
print(f\"Net P&L:          \${pnl.get('totalNetProfit', 0)}\")
print(f\"Executed trades:  {pnl.get('executedTrades', 0)}\")
print(f\"Rejected trades:  {pnl.get('rejectedTrades', 0)}\")
print(f\"Win rate:         {pnl.get('winRate', 0)}%\")
print(f\"Last trades:      {len(trades)}\")
"
    pending="$(curl -sf "${APPROVAL_URL}/approval/pending" | python3 -c "import sys,json; print(len(json.load(sys.stdin)))")"
    echo "Pending approvals:  ${pending}"
  else
    curl -sf "${SIMULATOR_URL}/simulation/dashboard"
    echo ""
    curl -sf "${APPROVAL_URL}/approval/pending"
  fi

  echo ""
  echo "==> Dashboard Flutter"
  echo "    cd arbitrage-platform-web && flutter run -d chrome"
  echo ""
  echo "==> Pending: aprueba desde el dashboard o WhatsApp"
  echo "    SI <opportunityId>"
  echo "    NO <opportunityId>"
}

main() {
  echo "==> Verificando servicios..."
  check_service "execution-simulator" "${SIMULATOR_URL}/simulation/health"
  check_service "whatsapp-approval" "${APPROVAL_URL}/approval/health"

  if ! docker ps --format '{{.Names}}' | grep -qx "${REDIS_CONTAINER}"; then
    echo "ERROR: contenedor Redis no encontrado: ${REDIS_CONTAINER}" >&2
    exit 1
  fi

  if [[ "${RESET}" == true ]]; then
    echo "==> Reseteando simulación..."
    post_json "${SIMULATOR_URL}/simulation/reset" "{}" >/dev/null
    echo "    Reset completado"
  fi

  echo "==> Cargando wallets demo..."
  post_json "${SIMULATOR_URL}/simulation/wallets/bulk" '[
    {"exchange":"BINANCE","asset":"BTC","balance":2},
    {"exchange":"BINANCE","asset":"USDT","balance":100000},
    {"exchange":"KRAKEN","asset":"BTC","balance":2},
    {"exchange":"KRAKEN","asset":"USD","balance":100000},
    {"exchange":"COINBASE","asset":"BTC","balance":2},
    {"exchange":"COINBASE","asset":"USD","balance":100000}
  ]' >/dev/null
  echo "    Wallets listas"

  echo ""
  echo "==> Inyectando ${TRADE_COUNT} trades (directo al simulador)..."

  # Trades variados para poblar KPIs, tabla y gráficas
  declare -a TRADES=(
    'COINBASE→BINANCE|{"buyExchange":"COINBASE","sellExchange":"BINANCE","buyPrice":73500,"sellPrice":73800,"volume":0.05}'
    'KRAKEN→BINANCE|{"buyExchange":"KRAKEN","sellExchange":"BINANCE","buyPrice":73400,"sellPrice":73650,"volume":0.03}'
    'BINANCE→COINBASE|{"buyExchange":"BINANCE","sellExchange":"COINBASE","buyPrice":73100,"sellPrice":73350,"volume":0.01}'
    'KRAKEN→COINBASE|{"buyExchange":"KRAKEN","sellExchange":"COINBASE","buyPrice":73200,"sellPrice":73400,"volume":0.02,"netProfit":1.12}'
    'BINANCE→KRAKEN|{"buyExchange":"BINANCE","sellExchange":"KRAKEN","buyPrice":73000,"sellPrice":73250,"volume":0.015}'
    'COINBASE→KRAKEN|{"buyExchange":"COINBASE","sellExchange":"KRAKEN","buyPrice":73300,"sellPrice":73550,"volume":0.025}'
  )

  local i=0
  while [[ "${i}" -lt "${TRADE_COUNT}" ]]; do
    entry="${TRADES[$((i % ${#TRADES[@]}))]}"
    label="${entry%%|*}"
    body="${entry#*|}"
    inject_trade "${label}" "${body}"
    i=$((i + 1))
    sleep 0.5
  done

  if [[ "${PENDING_COUNT}" -gt 0 ]]; then
    echo ""
    echo "==> Inyectando ${PENDING_COUNT} pending approvals (Redis → WhatsApp)..."
    local j=0
    while [[ "${j}" -lt "${PENDING_COUNT}" ]]; do
      ts="$(date +%s)"
      opp_id="demo-seed-${ts}-${j}"
      echo "    Publicando ${opp_id}"
      publish_pending_opportunity "${opp_id}"
      j=$((j + 1))
      sleep 1
    done
    echo "    Revisa WhatsApp o el panel Pending Approvals del dashboard"
  fi

  print_summary
  echo ""
  echo "Seed completado."
}

main "$@"
