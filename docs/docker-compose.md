# Docker Compose — Stack completo

Guía para levantar Redis, Evolution API, PostgreSQL y los 6 microservicios Spring Boot con un solo comando.

## Requisitos

- Docker Desktop o Docker Engine 24+
- Docker Compose v2
- ~4 GB RAM libres (build Maven de 6 servicios)
- Puertos libres: `6379`, `5433`, `8080`–`8086`

## Arranque

```bash
# Desde la raíz del repositorio
cp .env.example .env
```

Edita `.env`:

```env
EVOLUTION_API_KEY=tu-clave-segura-aqui
APPROVAL_AUTHORIZED_PHONE=5215512345678
SIMULATION_APPROVAL_REQUIRED=true
```

```bash
docker compose up --build
```

El primer build tarda **2–5 minutos** (Maven descarga dependencias por servicio). Builds posteriores usan cache de Docker.

Para ejecutar en segundo plano:

```bash
docker compose up --build -d
docker compose logs -f   # seguir logs
```

## Servicios y contenedores

| Servicio Compose | Contenedor | Puerto host | Imagen / build |
|---|---|---|---|
| `redis` | `crypto-arbitrage-redis` | 6379 | `redis:7.2-alpine` |
| `evolution-postgres` | `crypto-arbitrage-evolution-postgres` | 5433→5432 | `postgres:15-alpine` |
| `evolution-api` | `crypto-arbitrage-evolution-api` | 8080 | `evoapicloud/evolution-api:latest` |
| `market-data-binance-service` | `crypto-arbitrage-market-data-binance` | 8081 | Dockerfile local |
| `market-data-kraken-service` | `crypto-arbitrage-market-data-kraken` | 8082 | Dockerfile local |
| `market-data-coinbase-service` | `crypto-arbitrage-market-data-coinbase` | 8085 | Dockerfile local |
| `arbitrage-engine-service` | `crypto-arbitrage-arbitrage-engine` | 8083 | Dockerfile local |
| `whatsapp-approval-service` | `crypto-arbitrage-whatsapp-approval` | 8086 | Dockerfile local |
| `execution-simulator-service` | `crypto-arbitrage-execution-simulator` | 8084 | Dockerfile local |

## Red y volúmenes

**Red:** `crypto-arbitrage-net` (bridge). Los servicios se resuelven por nombre DNS interno (`redis`, `evolution-api`, `whatsapp-approval-service`, etc.).

**Volúmenes persistentes:**

| Volumen | Uso |
|---|---|
| `evolution_instances` | Sesiones WhatsApp (QR ya escaneado) |
| `evolution_postgres_data` | Base de datos de Evolution API |

Redis de microservicios **no** usa volumen persistente (Pub/Sub en memoria; AOF activo en contenedor).

## Orden de arranque (`depends_on`)

```
redis, evolution-postgres
    └── evolution-api
            └── whatsapp-approval-service
                    └── execution-simulator-service

redis
    └── market-data-binance-service ─┐
    └── market-data-kraken-service  ─┼── arbitrage-engine-service
    └── market-data-coinbase-service ┘
```

## Variables inyectadas por Compose

Todos los microservicios Spring reciben:

```yaml
SPRING_DATA_REDIS_HOST: redis
SPRING_DATA_REDIS_PORT: "6379"
```

Además:

| Servicio | Variables extra |
|---|---|
| `whatsapp-approval-service` | `EVOLUTION_BASE_URL`, `EVOLUTION_API_KEY`, `EVOLUTION_INSTANCE_NAME`, `APPROVAL_AUTHORIZED_PHONE` |
| `execution-simulator-service` | `SIMULATION_APPROVAL_REQUIRED` |
| `evolution-api` | `AUTHENTICATION_API_KEY` (desde `EVOLUTION_API_KEY`) |

Ver [variables-de-entorno.md](./variables-de-entorno.md) para el mapeo completo.

## Validación post-arranque

```bash
./scripts/health-check.sh
```

O manualmente:

```bash
curl http://localhost:8081/market-data/health
curl http://localhost:8082/market-data/health
curl http://localhost:8083/arbitrage/health
curl http://localhost:8084/simulation/dashboard
curl http://localhost:8085/market-data/health
curl http://localhost:8086/approval/health
```

## Post-arranque obligatorio: WhatsApp

Docker Compose **no** enrola WhatsApp automáticamente. Tras el primer `up`:

```bash
./scripts/setup-evolution.sh
```

Detalle paso a paso en [evolution-api-whatsapp.md](./evolution-api-whatsapp.md).

## Datos de demo

```bash
./scripts/seed-demo-data.sh --reset
```

Inyecta trades ejecutados y pending approvals para el dashboard. Ver también `POST /simulation/test/opportunity` en el README principal.

## Producción (VPS)

```bash
docker compose -f docker-compose.yml -f docker-compose.prod.yml up --build -d
```

`docker-compose.prod.yml` añade `restart: unless-stopped` y `PUBLIC_URL` para Evolution API.

Guía completa: [deploy-digitalocean.md](./deploy-digitalocean.md).

## CORS (Flutter Web)

Cada microservicio Spring incluye `config/CorsConfig.java` con:

```java
config.addAllowedOriginPattern("http://localhost:*");
```

Permite desarrollo Flutter en cualquier puerto localhost. En producción, preferir Nginx sirviendo Flutter y API en el mismo dominio.

## Comandos útiles

```bash
# Ver estado de contenedores
docker compose ps

# Reconstruir un solo servicio
docker compose up --build -d arbitrage-engine-service

# Detener todo
docker compose down

# Detener y borrar volúmenes (¡pierde sesión WhatsApp y DB Evolution!)
docker compose down -v

# Logs de un servicio
docker compose logs -f whatsapp-approval-service

# Redis CLI
docker exec -it crypto-arbitrage-redis redis-cli
```

## Monitorear Redis Pub/Sub

```bash
docker exec -it crypto-arbitrage-redis redis-cli SUBSCRIBE market.ticker
docker exec -it crypto-arbitrage-redis redis-cli SUBSCRIBE arbitrage.opportunity
docker exec -it crypto-arbitrage-redis redis-cli SUBSCRIBE trade.approved
docker exec -it crypto-arbitrage-redis redis-cli SUBSCRIBE trade.rejected
docker exec -it crypto-arbitrage-redis redis-cli SUBSCRIBE trade.simulated
```

## Desarrollo local (solo infraestructura)

Levanta Redis + Evolution sin recompilar microservicios:

```bash
docker compose up -d redis evolution-postgres evolution-api
```

Corre cada microservicio con Maven en terminales separadas (ver README principal, sección desarrollo local).

## Dockerfile de microservicios

Cada servicio Spring usa build multi-stage:

```dockerfile
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app
COPY mvnw .mvn pom.xml src ./
RUN chmod +x mvnw && ./mvnw clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]
```

## Troubleshooting

| Síntoma | Causa probable | Acción |
|---|---|---|
| Microservicio reinicia en loop | Redis no listo | `docker compose logs redis`; esperar y reiniciar servicio |
| Evolution API no arranca | PostgreSQL no healthy | `docker compose logs evolution-postgres` |
| `connection refused` en health | Build aún en curso | Esperar 2–5 min; revisar `docker compose ps` |
| WhatsApp no envía mensajes | Instancia no creada o QR no escaneado | Ejecutar `./scripts/setup-evolution.sh` |
| Webhook no llega | Webhook no configurado | `curl webhook/find/crypto-arbitrage` en Evolution |
| Respuesta ignorada (`UNAUTHORIZED`) | Teléfono no coincide con `.env` | Verificar `APPROVAL_AUTHORIZED_PHONE` formato E.164 sin `+` |
| Trades no se simulan | Aprobación pendiente | Responder `SI {id}` por WhatsApp o poner `SIMULATION_APPROVAL_REQUIRED=false` |
