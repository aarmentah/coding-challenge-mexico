# Variables de entorno

Referencia de configuración para Docker Compose y desarrollo local.

## Archivo `.env` (raíz del repositorio)

Copia desde `.env.example`:

```bash
cp .env.example .env
```

Docker Compose carga `.env` automáticamente para sustitución `${VAR}` en `docker-compose.yml`.

### Variables del archivo `.env`

| Variable | Obligatoria | Default | Descripción |
|---|---|---|---|
| `EVOLUTION_API_KEY` | Sí (producción) | `CHANGE_ME_EVOLUTION_KEY` | API key global de Evolution API. Debe coincidir en Evolution y `whatsapp-approval-service` |
| `APPROVAL_AUTHORIZED_PHONE` | Sí (con WhatsApp) | `521XXXXXXXXXX` | Teléfono E.164 **sin `+`** que recibe alertas y puede aprobar/rechazar |
| `PUBLIC_URL` | No (local) / Sí (VPS) | `http://localhost:8080` | URL pública del servidor para Evolution API (`SERVER_URL`) |
| `SIMULATION_APPROVAL_REQUIRED` | No | `true` | Si `true`, el simulador espera `trade.approved` vía WhatsApp. Si `false`, ejecuta directo desde `arbitrage.opportunity` |

### Ejemplo `.env` completo

```env
EVOLUTION_API_KEY=a1b2c3d4-e5f6-7890-abcd-ef1234567890
APPROVAL_AUTHORIZED_PHONE=5215512345678
PUBLIC_URL=http://164.92.xxx.xxx
SIMULATION_APPROVAL_REQUIRED=true
```

---

## Mapeo Docker Compose → Spring Boot

Spring Boot convierte variables de entorno con relaxed binding (`EVOLUTION_BASE_URL` → `evolution.base-url`).

### Todos los microservicios Spring

| Variable entorno | Propiedad Spring | Valor en Docker |
|---|---|---|
| `SPRING_DATA_REDIS_HOST` | `spring.data.redis.host` | `redis` |
| `SPRING_DATA_REDIS_PORT` | `spring.data.redis.port` | `6379` |

### whatsapp-approval-service

| Variable entorno | Propiedad Spring | Valor en Docker |
|---|---|---|
| `EVOLUTION_BASE_URL` | `evolution.base-url` | `http://evolution-api:8080` |
| `EVOLUTION_API_KEY` | `evolution.api-key` | Desde `.env` |
| `EVOLUTION_INSTANCE_NAME` | `evolution.instance-name` | `crypto-arbitrage` |
| `APPROVAL_AUTHORIZED_PHONE` | `approval.authorized-phone` | Desde `.env` |

Propiedades adicionales en `application.yml` (no sobreescritas por Compose):

| Propiedad | Default | Descripción |
|---|---|---|
| `approval.expiration-minutes` | `5` | Minutos antes de expirar una solicitud |
| `approval.default-language` | `es-MX` | Idioma de mensajes |
| `arbitrage.topic.opportunity` | `arbitrage.opportunity` | Topic Redis de entrada |
| `trade.topic.approved` | `trade.approved` | Topic Redis al aprobar |
| `trade.topic.rejected` | `trade.rejected` | Topic Redis al rechazar |
| `evolution.endpoints.send-message` | `/message/sendText/{instanceName}` | Endpoint Evolution para enviar |

### execution-simulator-service

| Variable entorno | Propiedad Spring | Valor en Docker |
|---|---|---|
| `SIMULATION_APPROVAL_REQUIRED` | `simulation.approval-required` | Desde `.env` (default `true`) |

Comportamiento según valor:

| Valor | Subscriber activo | Flujo |
|---|---|---|
| `true` | `TradeApprovedSubscriber`, `TradeRejectedSubscriber` | Espera `trade.approved` / ignora oportunidades directas |
| `false` | `ArbitrageOpportunitySubscriber` | Simula directo desde `arbitrage.opportunity` |

---

## Evolution API (variables en docker-compose.yml)

Configuradas directamente en `docker-compose.yml`, no en `.env` del usuario (excepto API key):

| Variable | Valor | Descripción |
|---|---|---|
| `AUTHENTICATION_API_KEY` | `${EVOLUTION_API_KEY}` | Clave de autenticación global |
| `SERVER_URL` | `${PUBLIC_URL}` o `http://localhost:8080` | URL pública desde el host |
| `DATABASE_ENABLED` | `true` | Persistencia en PostgreSQL |
| `DATABASE_PROVIDER` | `postgresql` | Motor de base de datos |
| `DATABASE_CONNECTION_URI` | `postgresql://evolution:evolution@evolution-postgres:5432/evolution?schema=evolution_api` | Conexión interna Docker |
| `DATABASE_CONNECTION_CLIENT_NAME` | `crypto_arbitrage` | Identificador de instalación |
| `CACHE_REDIS_ENABLED` | `true` | Cache Redis activo |
| `CACHE_REDIS_URI` | `redis://redis:6379/1` | DB 1 (microservicios usan DB 0) |
| `CACHE_REDIS_PREFIX_KEY` | `evolution_crypto_arbitrage` | Prefijo para evitar colisiones |
| `DEL_INSTANCE` | `false` | No borrar instancias al desconectar |

### PostgreSQL (evolution-postgres)

| Variable | Valor |
|---|---|
| `POSTGRES_DB` | `evolution` |
| `POSTGRES_USER` | `evolution` |
| `POSTGRES_PASSWORD` | `evolution` |
| Puerto host | `5433` → `5432` contenedor |

---

## Desarrollo local (Maven, sin Docker para microservicios)

Cuando corres `./mvnw spring-boot:run`, los defaults de `application.yml` usan:

```yaml
spring.data.redis.host: localhost
spring.data.redis.port: 6379
evolution.base-url: http://localhost:8080
```

Puedes exportar variables antes de arrancar:

```bash
export SPRING_DATA_REDIS_HOST=localhost
export EVOLUTION_BASE_URL=http://localhost:8080
export EVOLUTION_API_KEY=tu-clave
export APPROVAL_AUTHORIZED_PHONE=5215512345678
export SIMULATION_APPROVAL_REQUIRED=true

cd whatsapp-approval-service && ./mvnw spring-boot:run
```

---

## Topics Redis (configurables en application.yml)

| Topic | Productor | Consumidor(es) |
|---|---|---|
| `market.ticker` | market-data-* | arbitrage-engine |
| `arbitrage.opportunity` | arbitrage-engine | whatsapp-approval, execution-simulator* |
| `trade.approved` | whatsapp-approval | execution-simulator |
| `trade.rejected` | whatsapp-approval | execution-simulator |
| `trade.simulated` | execution-simulator | UI / monitoreo |

\* `execution-simulator` solo consume `arbitrage.opportunity` directamente si `SIMULATION_APPROVAL_REQUIRED=false`.
