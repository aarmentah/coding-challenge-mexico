#!/usr/bin/env bash
# Bootstrap inicial para Droplet Ubuntu (DigitalOcean).
# Ejecutar como root: ./scripts/bootstrap-do.sh
set -euo pipefail

if [[ "${EUID}" -ne 0 ]]; then
  echo "Ejecuta como root: sudo $0"
  exit 1
fi

echo "==> Actualizando sistema..."
apt-get update -qq
DEBIAN_FRONTEND=noninteractive apt-get upgrade -y -qq

echo "==> Instalando dependencias..."
apt-get install -y -qq git curl ca-certificates ufw nginx

if ! command -v docker &>/dev/null; then
  echo "==> Instalando Docker..."
  curl -fsSL https://get.docker.com | sh
  systemctl enable docker
  systemctl start docker
else
  echo "==> Docker ya instalado"
fi

echo "==> Configurando firewall básico..."
ufw allow OpenSSH
ufw allow 80/tcp
ufw allow 443/tcp
ufw allow 8080:8086/tcp
echo "y" | ufw enable || true

echo "==> Creando directorio web..."
mkdir -p /var/www/crypto-arbitrage
chown -R www-data:www-data /var/www/crypto-arbitrage

echo ""
echo "Bootstrap completado."
echo ""
echo "Siguientes pasos:"
echo "  1. git clone <tu-repo> && cd coding-challenge-mexico"
echo "  2. cp .env.example .env && nano .env"
echo "  3. docker compose -f docker-compose.yml -f docker-compose.prod.yml up --build -d"
echo "  4. ./scripts/setup-evolution.sh"
echo "  5. ./scripts/health-check.sh"
echo ""
echo "Guía completa: docs/deploy-digitalocean.md"
