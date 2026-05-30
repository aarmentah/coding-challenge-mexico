#!/usr/bin/env bash
# Inyecta una oportunidad de prueba en Redis → whatsapp-approval → WhatsApp.
# Nota: POST /simulation/test/opportunity NO pasa por WhatsApp (va directo al simulador).
set -euo pipefail

OPP_ID="${1:-demo-whatsapp-$(date +%s)}"

PAYLOAD=$(cat <<EOF
{"id":"${OPP_ID}","buyExchange":"COINBASE","sellExchange":"BINANCE","baseSymbol":"BTC","buySymbol":"BTCUSD","sellSymbol":"BTCUSDT","buyPrice":73500.00,"sellPrice":73800.00,"volume":0.05,"grossProfit":15.00,"grossProfitPercent":0.4082,"buyFee":3.675,"sellFee":3.69,"totalFees":7.365,"netProfit":7.635,"netProfitPercent":0.2078,"detectedAt":"$(date -u +%Y-%m-%dT%H:%M:%SZ)","status":"DETECTED"}
EOF
)

echo "==> Publicando en Redis topic arbitrage.opportunity"
echo "    Opportunity ID: ${OPP_ID}"

docker exec crypto-arbitrage-redis redis-cli PUBLISH arbitrage.opportunity "${PAYLOAD}" >/dev/null

sleep 2

echo ""
echo "==> Estado approval service:"
curl -s http://localhost:8086/approval/pending | python3 -m json.tool 2>/dev/null || curl -s http://localhost:8086/approval/pending

echo ""
echo "==> Responde por WhatsApp:"
echo "    SI ${OPP_ID}"
echo "    NO ${OPP_ID}"
echo ""
echo "==> O aprueba manualmente:"
echo "    curl -X POST http://localhost:8086/approval/manual/${OPP_ID}/approve"
echo ""
echo "==> Ver simulación:"
echo "    curl -s http://localhost:8084/simulation/dashboard | jq"
