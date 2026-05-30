# Crypto Arbitrage Dashboard (Flutter Web)

Dashboard administrativo para la plataforma de arbitraje. Consume los microservicios backend vía REST.

## Requisitos

- Flutter 3.41+ (Dart 3.11+)
- Backend levantado (`docker compose up`)

## Desarrollo local

```bash
cd arbitrage-platform-web
flutter pub get
flutter run -d chrome
```

Por defecto apunta a `http://localhost:8081`–`8086`.

## Build producción

Con IP del servidor (puertos expuestos):

```bash
flutter build web --release --dart-define=API_HOST=http://TU_IP
```

Con Nginx reverse proxy (mismo origen, URLs relativas):

```bash
flutter build web --release
```

Despliega `build/web/` en `/var/www/crypto-arbitrage/` (ver [docs/deploy-digitalocean.md](../docs/deploy-digitalocean.md)).

## Estructura

```
lib/
├── main.dart
├── config/api_config.dart
├── models/
├── repositories/dashboard_repository.dart
├── services/api_service.dart
├── screens/dashboard_screen.dart
├── widgets/
└── theme/
```

## Endpoints consumidos

| Servicio | Base | Ejemplo |
|----------|------|---------|
| Simulator | `:8084` | `GET /simulation/dashboard` |
| Approval | `:8086` | `GET /approval/pending` |
| Arbitrage | `:8083` | `GET /arbitrage/latest` |
| Market data | `:8081–8085` | `GET /market-data/health` |

Acciones: `POST /approval/manual/{id}/approve|reject`, `POST /simulation/reset`.

## Tests

```bash
flutter test
flutter analyze
```
