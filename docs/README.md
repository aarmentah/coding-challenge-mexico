# Documentación — Sistema de Arbitraje Bitcoin

Índice de guías operativas del proyecto.

## Guías

| Documento | Contenido |
|---|---|
| [arquitectura.md](./arquitectura.md) | Diagrama completo + mapa de tecnologías |
| [docker-compose.md](./docker-compose.md) | Levantar el stack backend con Docker |
| [flutter-dashboard.md](./flutter-dashboard.md) | Dashboard Flutter Web (`arbitrage-platform-web/`) |
| [evolution-api-whatsapp.md](./evolution-api-whatsapp.md) | Enrolar WhatsApp, webhook y flujo de aprobación |
| [variables-de-entorno.md](./variables-de-entorno.md) | Referencia de `.env` y variables por servicio |
| [deploy-digitalocean.md](./deploy-digitalocean.md) | Deploy en VPS (DigitalOcean, Nginx, Flutter) |
| [preparar-repo.md](./preparar-repo.md) | Checklist antes de subir al repositorio |

## Inicio rápido

```bash
cp .env.example .env          # Editar EVOLUTION_API_KEY y APPROVAL_AUTHORIZED_PHONE
docker compose up --build -d  # Backend: Redis, Evolution, 6 microservicios
./scripts/setup-evolution.sh  # WhatsApp: instancia + QR + webhook
./scripts/health-check.sh     # Validar health de todos los servicios
./scripts/seed-demo-data.sh --reset   # Datos demo para el dashboard (opcional)
```

Dashboard Flutter:

```bash
cd arbitrage-platform-web && flutter pub get && flutter run -d chrome
```

## Scripts (`scripts/`)

| Script | Descripción |
|--------|-------------|
| [setup-evolution.sh](../scripts/setup-evolution.sh) | Crear instancia WhatsApp, QR y webhook |
| [show-whatsapp-qr.sh](../scripts/show-whatsapp-qr.sh) | Mostrar QR en navegador (no escanear ASCII de Docker) |
| [health-check.sh](../scripts/health-check.sh) | Validar health de todos los servicios |
| [seed-demo-data.sh](../scripts/seed-demo-data.sh) | Poblar trades + pending approvals de demo |
| [inject-test-opportunity.sh](../scripts/inject-test-opportunity.sh) | Inyectar una oportunidad vía Redis → WhatsApp |
| [bootstrap-do.sh](../scripts/bootstrap-do.sh) | Bootstrap inicial en Ubuntu (Docker, UFW, Nginx) |

## Estructura del repositorio

```
coding-challenge-mexico/
├── arbitrage-engine-service/       # Detección de arbitraje (:8083)
├── execution-simulator-service/      # Simulador + dashboard API (:8084)
├── market-data-binance-service/    # WebSocket Binance (:8081)
├── market-data-kraken-service/     # WebSocket Kraken (:8082)
├── market-data-coinbase-service/   # WebSocket Coinbase (:8085)
├── whatsapp-approval-service/      # Aprobación WhatsApp (:8086)
├── arbitrage-platform-web/         # Dashboard Flutter Web
├── deploy/nginx/                   # Config Nginx para producción
├── docs/                           # Documentación
├── scripts/                        # Automatización operativa
├── docker-compose.yml
├── docker-compose.prod.yml         # Override producción (restart, PUBLIC_URL)
└── .env.example
```

## Puertos expuestos

| Puerto | Servicio |
|---|---|
| 6379 | Redis |
| 8080 | Evolution API |
| 5433 | PostgreSQL (Evolution) |
| 8081 | market-data-binance-service |
| 8082 | market-data-kraken-service |
| 8083 | arbitrage-engine-service |
| 8084 | execution-simulator-service |
| 8085 | market-data-coinbase-service |
| 8086 | whatsapp-approval-service |

## Qué no subir al repo

- `.env` (secretos locales)
- `whatsapp-qr.html` (generado por `show-whatsapp-qr.sh`)
- `target/`, `build/`, `.dart_tool/` (artefactos de build)

Ver [.gitignore](../.gitignore) en la raíz.

## Arquitectura

→ **[arquitectura.md](./arquitectura.md)**
