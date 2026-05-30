# Dashboard Flutter Web

Guía del frontend en `arbitrage-platform-web/`.

## Arranque

```bash
# Backend primero
docker compose up -d
./scripts/health-check.sh

# Dashboard
cd arbitrage-platform-web
flutter pub get
flutter run -d chrome
```

## Configuración de API

| Modo | Comando build | URLs |
|------|---------------|------|
| Local | `flutter run -d chrome` | `localhost:8081`–`8086` |
| VPS (puertos abiertos) | `--dart-define=API_HOST=http://IP` | `http://IP:8084/simulation/...` |
| Nginx mismo origen | `flutter build web` (sin define) | `/simulation/...` relativas |

Variable: `API_HOST` en `lib/config/api_config.dart`.

## Funcionalidades

- KPIs: Net P&L, Executed Trades, Opportunities, Win Rate
- Gráficas: Cumulative P&L, Volume by Exchange
- Pending Approvals con Approve/Reject
- Tabla Latest Simulated Trades
- Wallet Balances
- Polling cada 3 segundos
- Badge Online/Offline
- Reset Simulation

## CORS

Los microservicios incluyen `CorsConfig` con `http://localhost:*`. En producción con Nginx sirviendo Flutter y API en el mismo dominio, CORS no aplica. Si Flutter está en otro origen, agrega tu dominio en `CorsConfig` de cada servicio.

## Sembrar datos de prueba

```bash
./scripts/seed-demo-data.sh --reset
```

## Deploy

Ver [deploy-digitalocean.md](./deploy-digitalocean.md).
