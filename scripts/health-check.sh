#!/usr/bin/env bash
# Valida que todos los servicios del backend respondan.
set -euo pipefail

JQ=""
if command -v jq &>/dev/null; then
  JQ="jq"
fi

check() {
  local name="$1"
  local url="$2"
  local filter="${3:-.}"

  printf "%-22s " "${name}"
  if response=$(curl -sf --max-time 10 "${url}" 2>/dev/null); then
    if [[ -n "${JQ}" ]]; then
      echo "${response}" | jq -c "${filter}" 2>/dev/null || echo "OK"
    else
      echo "OK"
    fi
  else
    echo "FAIL (${url})"
    return 1
  fi
}

failed=0

check "Binance"       "http://localhost:8081/market-data/health"     '{service, connected, publishedMessages}' || failed=1
check "Kraken"        "http://localhost:8082/market-data/health"     '{service, connected, publishedMessages}' || failed=1
check "Coinbase"      "http://localhost:8085/market-data/health"     '{service, connected, publishedMessages}' || failed=1
check "Arbitrage"     "http://localhost:8083/arbitrage/health"       '{cachedExchangeCount, detectedOpportunities}' || failed=1
check "Simulator"     "http://localhost:8084/simulation/health"      '{supportedExchanges, consumedOpportunities}' || failed=1
check "Dashboard"     "http://localhost:8084/simulation/dashboard"   '{summary}' || failed=1
check "Approval"      "http://localhost:8086/approval/health"        '{service, pendingApprovals, totalApprovals}' || failed=1

echo ""
if [[ "${failed}" -eq 0 ]]; then
  echo "Todos los health checks pasaron."
else
  echo "Algunos checks fallaron. ¿Stack levantado? → docker compose ps"
  exit 1
fi
