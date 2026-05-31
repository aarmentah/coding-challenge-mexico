# Sistema de Arbitraje Bitcoin

Plataforma de microservicios en **Java 21 + Spring Boot 3.5** + **Flutter Web** que detecta oportunidades de arbitraje entre **Binance**, **Kraken** y **Coinbase**, solicita **aprobación humana vía WhatsApp** (Evolution API) y simula la ejecución con wallets ficticias. La comunicación entre servicios es **Redis Pub/Sub**; no hay conexión real a exchanges para ejecutar órdenes.

## Estructura del repositorio

```
├── arbitrage-engine-service/       # Motor de arbitraje (:8083)
├── execution-simulator-service/      # Simulador, wallets, P&L (:8084)
├── market-data-binance-service/    # Market data Binance (:8081)
├── market-data-kraken-service/     # Market data Kraken (:8082)
├── market-data-coinbase-service/   # Market data Coinbase (:8085)
├── whatsapp-approval-service/      # Aprobación WhatsApp (:8086)
├── arbitrage-platform-web/         # Dashboard admin Flutter Web
├── deploy/nginx/                   # Nginx para producción
├── docs/                             # Documentación
├── scripts/                          # Scripts operativos
├── docker-compose.yml
├── docker-compose.prod.yml
└── .env.example
```

## Documentación

| Recurso | Descripción |
|---|---|
| [docs/README.md](./docs/README.md) | **Índice** de toda la documentación |
| [docs/arquitectura.md](./docs/arquitectura.md) | Diagrama completo + stack tecnológico |
| [docs/docker-compose.md](./docs/docker-compose.md) | Levantar el stack backend |
| [docs/flutter-dashboard.md](./docs/flutter-dashboard.md) | Dashboard Flutter Web |
| [docs/evolution-api-whatsapp.md](./docs/evolution-api-whatsapp.md) | WhatsApp: enrolar, webhook, SI/NO |
| [docs/variables-de-entorno.md](./docs/variables-de-entorno.md) | Referencia de `.env` |
| [docs/deploy-digitalocean.md](./docs/deploy-digitalocean.md) | Deploy en VPS DigitalOcean |

## Scripts

| Script | Uso |
|--------|-----|
| [scripts/setup-evolution.sh](./scripts/setup-evolution.sh) | WhatsApp: create + QR + webhook |
| [scripts/health-check.sh](./scripts/health-check.sh) | Validar todos los servicios |
| [scripts/seed-demo-data.sh](./scripts/seed-demo-data.sh) | Poblar dashboard con datos demo |
| [scripts/inject-test-opportunity.sh](./scripts/inject-test-opportunity.sh) | Oportunidad de prueba → WhatsApp |
| [scripts/show-whatsapp-qr.sh](./scripts/show-whatsapp-qr.sh) | QR en navegador |
| [scripts/bootstrap-do.sh](./scripts/bootstrap-do.sh) | Bootstrap Ubuntu en VPS |

## Inicio rápido

```bash
cp .env.example .env                    # Editar EVOLUTION_API_KEY y APPROVAL_AUTHORIZED_PHONE
docker compose up --build -d            # Backend completo
./scripts/setup-evolution.sh            # WhatsApp (post-arranque)
./scripts/health-check.sh               # Verificar servicios
./scripts/seed-demo-data.sh --reset     # Datos demo (opcional)

cd arbitrage-platform-web && flutter pub get && flutter run -d chrome   # Dashboard
```

> **No commitear** `.env` ni `whatsapp-qr.html`. Usa `.env.example` como plantilla.

## Stack común

> Diagrama visual de todas las tecnologías: **[docs/arquitectura.md § 8](./docs/arquitectura.md#8-stack-tecnológico-completo)**

| Tecnología | Uso |
|---|---|
| Java 21 | Runtime |
| Spring Boot 3.5.14 | Framework |
| Spring WebFlux | API REST reactiva |
| Spring Data Redis Reactive | Pub/Sub |
| Reactor | Programación reactiva |
| Jackson | Serialización JSON |
| Lombok | Boilerplate |
| Maven | Build |
| Docker Compose | Orquestación local |
| Evolution API | Integración WhatsApp |
| PostgreSQL 15 | Persistencia Evolution API |
| Flutter Web | Dashboard admin (`arbitrage-platform-web/`) |

---

## Arquitectura general

> Diagramas detallados (Docker, Redis, WhatsApp, secuencia, APIs): **[docs/arquitectura.md](./docs/arquitectura.md)**

```mermaid
flowchart TB
    subgraph Exchanges["Exchanges (WebSocket)"]
        BIN[Binance BTC/USDT]
        KRA[Kraken BTC/USD]
        COB[Coinbase BTC/USD]
    end

    subgraph Services["Microservicios"]
        MDB[market-data-binance-service<br/>:8081]
        MDK[market-data-kraken-service<br/>:8082]
        MDC[market-data-coinbase-service<br/>:8085]
        AE[arbitrage-engine-service<br/>:8083]
        WA[whatsapp-approval-service<br/>:8086]
        ES[execution-simulator-service<br/>:8084]
    end

    subgraph Infra["Infraestructura"]
        REDIS[(Redis :6379)]
        EVO[Evolution API :8080]
        PG[(PostgreSQL :5433)]
    end

    BIN -->|bookTicker WS| MDB
    KRA -->|ticker WS| MDK
    COB -->|ticker WS| MDC

    MDB -->|PUBLISH market.ticker| REDIS
    MDK -->|PUBLISH market.ticker| REDIS
    MDC -->|PUBLISH market.ticker| REDIS

    REDIS -->|SUBSCRIBE market.ticker| AE
    AE -->|PUBLISH arbitrage.opportunity| REDIS

    REDIS -->|SUBSCRIBE arbitrage.opportunity| WA
    WA <-->|WhatsApp| EVO
    EVO --- PG
    EVO --- REDIS

    WA -->|PUBLISH trade.approved/rejected| REDIS
    REDIS -->|SUBSCRIBE trade.approved| ES
    ES -->|PUBLISH trade.simulated| REDIS

    MDB -.->|REST| UI[UI / curl]
    MDK -.->|REST| UI
    MDC -.->|REST| UI
    AE -.->|REST| UI
    WA -.->|REST| UI
    ES -.->|REST| UI
```

## Flujo de datos (Redis Pub/Sub)

```mermaid
sequenceDiagram
    participant B as Binance WS
    participant K as Kraken WS
    participant C as Coinbase WS
    participant MDB as market-data-binance
    participant MDK as market-data-kraken
    participant MDC as market-data-coinbase
    participant R as Redis
    participant AE as arbitrage-engine
    participant WA as whatsapp-approval
    participant EVO as Evolution API
    participant OP as Operador WhatsApp
    participant ES as execution-simulator

    B->>MDB: bookTicker BTCUSDT
    K->>MDK: ticker BTC/USD
    C->>MDC: ticker BTC-USD

    MDB->>R: market.ticker (JSON MarketTicker)
    MDK->>R: market.ticker (JSON MarketTicker)
    MDC->>R: market.ticker (JSON MarketTicker)

    R->>AE: market.ticker
    Note over AE: Compara todos los exchanges<br/>disponibles (all vs all)<br/>Calcula fees y net profit
    AE->>R: arbitrage.opportunity (JSON)

    R->>WA: arbitrage.opportunity
    WA->>EVO: sendText → operador
    EVO->>OP: "Responde SI {id} / NO {id}"
    OP->>EVO: SI {id}
    EVO->>WA: webhook MESSAGES_UPSERT
    WA->>R: trade.approved

    R->>ES: trade.approved
    Note over ES: Valida wallets ficticias<br/>Simula compra/venta
    ES->>R: trade.simulated (JSON)
```

> Con `SIMULATION_APPROVAL_REQUIRED=false`, `execution-simulator` consume `arbitrage.opportunity` directamente (sin WhatsApp). Ver [variables-de-entorno.md](./docs/variables-de-entorno.md).

### Topics Redis

| Topic | Productor | Consumidor | Payload |
|---|---|---|---|
| `market.ticker` | market-data-binance, market-data-kraken, market-data-coinbase | arbitrage-engine | `MarketTicker` normalizado |
| `arbitrage.opportunity` | arbitrage-engine | whatsapp-approval | `ArbitrageOpportunity` |
| `trade.approved` | whatsapp-approval | execution-simulator | `ArbitrageOpportunity` |
| `trade.rejected` | whatsapp-approval | execution-simulator | `RejectedTradePayload` |
| `trade.simulated` | execution-simulator | *(UI / monitoreo)* | `SimulatedTrade` |

---

## Infraestructura local

> Guía detallada: [docs/docker-compose.md](./docs/docker-compose.md) · WhatsApp: [docs/evolution-api-whatsapp.md](./docs/evolution-api-whatsapp.md)

### Opción A — Stack completo con Docker Compose (recomendado)

```bash
cp .env.example .env
docker compose up --build
./scripts/setup-evolution.sh      # post-arranque: instancia WhatsApp + webhook
./scripts/health-check.sh
```

**Servicios expuestos:**

| Servicio | Puerto | Contenedor |
|---|---|---|
| Redis | 6379 | `crypto-arbitrage-redis` |
| Evolution API | 8080 | `crypto-arbitrage-evolution-api` |
| PostgreSQL (Evolution) | 5433 → 5432 | `crypto-arbitrage-evolution-postgres` |
| market-data-binance-service | 8081 | `crypto-arbitrage-market-data-binance` |
| market-data-kraken-service | 8082 | `crypto-arbitrage-market-data-kraken` |
| arbitrage-engine-service | 8083 | `crypto-arbitrage-arbitrage-engine` |
| execution-simulator-service | 8084 | `crypto-arbitrage-execution-simulator` |
| market-data-coinbase-service | 8085 | `crypto-arbitrage-market-data-coinbase` |
| whatsapp-approval-service | 8086 | `crypto-arbitrage-whatsapp-approval` |

Red: `crypto-arbitrage-net` · Volúmenes: `evolution_instances`, `evolution_postgres_data`

#### Validación rápida

```bash
curl http://localhost:8081/market-data/health
curl http://localhost:8082/market-data/health
curl http://localhost:8083/arbitrage/health
curl http://localhost:8084/simulation/dashboard
curl http://localhost:8085/market-data/health
curl http://localhost:8086/approval/health
```

#### WhatsApp (resumen)

| Paso | Dónde | Qué |
|---|---|---|
| Enrolar bot (QR) | Evolution API `:8080` | `instance/create` + `instance/connect` |
| Destinatario alertas | `.env` → `APPROVAL_AUTHORIZED_PHONE` | No es endpoint de Evolution |
| Webhook respuestas | Evolution → `whatsapp-approval-service:8086/webhook/evolution` | Evento `MESSAGES_UPSERT` |
| Responder | WhatsApp del operador | `SI {id}` o `NO {id}` |

Ver guía completa: [docs/evolution-api-whatsapp.md](./docs/evolution-api-whatsapp.md)

### Opción B — Desarrollo local (Maven)

Arranca solo Redis con Docker y corre cada microservicio con `./mvnw spring-boot:run`:

```bash
docker compose up -d redis
```

En terminales separadas:

```bash
cd market-data-binance-service  && ./mvnw spring-boot:run
cd market-data-kraken-service    && ./mvnw spring-boot:run
cd market-data-coinbase-service  && ./mvnw spring-boot:run
cd arbitrage-engine-service      && ./mvnw spring-boot:run
cd whatsapp-approval-service     && ./mvnw spring-boot:run
cd execution-simulator-service   && ./mvnw spring-boot:run
```

### Monitorear Redis (opcional)

```bash
# Tickers de mercado
docker exec -it crypto-arbitrage-redis redis-cli SUBSCRIBE market.ticker

# Oportunidades de arbitraje
docker exec -it crypto-arbitrage-redis redis-cli SUBSCRIBE arbitrage.opportunity

# Trades simulados
docker exec -it crypto-arbitrage-redis redis-cli SUBSCRIBE trade.simulated

# Aprobaciones / rechazos
docker exec -it crypto-arbitrage-redis redis-cli SUBSCRIBE trade.approved
docker exec -it crypto-arbitrage-redis redis-cli SUBSCRIBE trade.rejected
```

---

## Microservicios

### Resumen

| Servicio | Puerto | Objetivo |
|---|---|---|
| [market-data-binance-service](#market-data-binance-service) | 8081 | Ingesta precios BTC/USDT desde Binance y publica tickers normalizados |
| [market-data-kraken-service](#market-data-kraken-service) | 8082 | Ingesta precios BTC/USD desde Kraken y publica tickers normalizados |
| [market-data-coinbase-service](#market-data-coinbase-service) | 8085 | Ingesta precios BTC/USD desde Coinbase y publica tickers normalizados |
| [arbitrage-engine-service](#arbitrage-engine-service) | 8083 | Detecta arbitraje cross-exchange entre todos los exchanges disponibles |
| [execution-simulator-service](#execution-simulator-service) | 8084 | Simula ejecución (Binance/Kraken/Coinbase), wallets ficticias, dashboard, P&L y endpoint demo |
| [whatsapp-approval-service](#whatsapp-approval-service) | 8086 | Envía oportunidades a WhatsApp vía Evolution API y publica `trade.approved` / `trade.rejected` |

---

## market-data-binance-service

**Objetivo:** Conectarse al WebSocket de Binance (`btcusdt@bookTicker`), normalizar el mejor bid/ask a un `MarketTicker`, guardarlo en memoria y publicarlo en Redis (`market.ticker`).

**Package base:** `com.synapsesai.marketdata.binance`

**Flujo interno:**

```mermaid
flowchart LR
    WS[Binance WebSocket] --> Client[BinanceWebSocketClient]
    Client --> Cache[MarketDataCache]
    Client --> Pub[MarketTickerPublisher]
    Pub --> Redis[(market.ticker)]
    Cache --> API[MarketDataController]
```

### Endpoints REST

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/market-data/latest` | Todos los tickers en cache |
| GET | `/market-data/latest/{exchange}/{symbol}` | Ticker específico |
| GET | `/market-data/health` | Estado del servicio |
| GET | `/actuator/health` | Health de Spring Actuator |

### Curls de verificación

```bash
# Health — conexión WS, Redis y mensajes publicados
curl -s http://localhost:8081/market-data/health | jq

# Últimos tickers en memoria
curl -s http://localhost:8081/market-data/latest | jq

# Ticker específico de Binance
curl -s http://localhost:8081/market-data/latest/BINANCE/BTCUSDT | jq

# Actuator
curl -s http://localhost:8081/actuator/health | jq
```

**Qué validar en `/market-data/health`:**

- `connected: true` — WebSocket activo
- `redisConnected: true`
- `publishedMessages` incrementando
- `lastPublishedAt` con timestamp reciente

---

## market-data-kraken-service

**Objetivo:** Conectarse al WebSocket v2 de Kraken, suscribirse al ticker `BTC/USD`, normalizar a `MarketTicker` (símbolo `BTCUSD`) y publicar en Redis (`market.ticker`).

**Package base:** `com.synapsesai.marketdata.kraken`

**Flujo interno:** Idéntico al servicio Binance, adaptado al protocolo Kraken.

### Endpoints REST

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/market-data/latest` | Todos los tickers en cache |
| GET | `/market-data/latest/{exchange}/{symbol}` | Ticker específico |
| GET | `/market-data/health` | Estado del servicio |
| GET | `/actuator/health` | Health de Spring Actuator |

### Curls de verificación

```bash
# Health
curl -s http://localhost:8082/market-data/health | jq

# Últimos tickers en memoria
curl -s http://localhost:8082/market-data/latest | jq

# Ticker específico de Kraken
curl -s http://localhost:8082/market-data/latest/KRAKEN/BTCUSD | jq

# Actuator
curl -s http://localhost:8082/actuator/health | jq
```

---

## market-data-coinbase-service

**Objetivo:** Conectarse al WebSocket de Coinbase Advanced Trade (`ticker` para `BTC-USD`), normalizar el mejor bid/ask a un `MarketTicker` (símbolo `BTCUSD`) y publicar en Redis (`market.ticker`).

**Package base:** `com.synapsesai.marketdata.coinbase`

**Flujo interno:** Idéntico al resto de servicios market-data, adaptado al protocolo Coinbase.

### Endpoints REST

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/market-data/latest` | Todos los tickers en cache |
| GET | `/market-data/latest/{exchange}/{symbol}` | Ticker específico |
| GET | `/market-data/health` | Estado del servicio |
| GET | `/actuator/health` | Health de Spring Actuator |

### Curls de verificación

```bash
# Health
curl -s http://localhost:8085/market-data/health | jq

# Últimos tickers en memoria
curl -s http://localhost:8085/market-data/latest | jq

# Ticker específico de Coinbase
curl -s http://localhost:8085/market-data/latest/COINBASE/BTCUSD | jq

# Actuator
curl -s http://localhost:8085/actuator/health | jq
```

---

## arbitrage-engine-service

**Objetivo:** Consumir tickers de todos los exchanges desde `market.ticker`, mantener un cache por exchange y evaluar arbitraje **all vs all** (cada par de exchanges en ambas direcciones, sin comparar un exchange contra sí mismo). Descuenta fees configurables por exchange y publica oportunidades con `netProfit > minimum-net-profit` en `arbitrage.opportunity`.

**Package base:** `com.synapsesai.arbitrage.engine`

**Exchanges soportados (configurables):**

| Exchange | Símbolo | Fee default |
|---|---|---|
| BINANCE | BTCUSDT | 0.001 |
| KRAKEN | BTCUSD | 0.001 |
| COINBASE | BTCUSD | 0.0012 |

**Lógica de detección:**

```mermaid
flowchart TD
    T[market.ticker] --> Cache[MarketTickerCache]
    Cache --> Eval{¿≥ 2 exchanges?}
    Eval -->|No| Wait[Esperar más tickers]
    Eval -->|Sí| Pairs[Comparar todos los pares buy≠sell]
    Pairs --> Spread{sellPrice > buyPrice?}
    Spread -->|No| Skip[Descartar]
    Spread -->|Sí| Calc[Calcular volumen, fees y net profit]
    Calc --> Dedup{¿Duplicado reciente?}
    Dedup -->|Sí| Skip
    Dedup -->|No| Pub[PUBLICAR arbitrage.opportunity]
```

**Reglas de arbitraje:**

- `buyPrice = buyTicker.askPrice`, `sellPrice = sellTicker.bidPrice`
- Solo evalúa si `sellPrice > buyPrice`
- `volume = min(askQty, bidQty)`; si alguno es `null` o cero → usa `default-volume` (0.01 BTC)
- `grossProfit = (sellPrice - buyPrice) × volume`
- `netProfit = grossProfit - buyFee - sellFee`
- Deduplicación por `buyExchange:sellExchange:buyPrice:sellPrice` con ventana configurable (`deduplication-window-ms`, default 1 s)

**Configuración (`application.yml`):**

```yaml
arbitrage:
  topic:
    opportunity: arbitrage.opportunity
  default-volume: 0.01
  default-fee: 0.001
  minimum-net-profit: 0.00
  base-symbol: BTC
  deduplication-window-ms: 1000
  fee:
    BINANCE: 0.001
    KRAKEN: 0.001
    COINBASE: 0.0012
```

Para agregar un nuevo exchange solo hay que publicar `MarketTicker` en `market.ticker` y registrar su fee en la configuración; no requiere cambios de código.

### Endpoints REST

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/arbitrage/latest` | Oportunidades detectadas en memoria |
| GET | `/arbitrage/health` | Estado del servicio |
| GET | `/actuator/health` | Health de Spring Actuator |

### Curls de verificación

```bash
# Health — topics, exchanges cacheados y contadores
curl -s http://localhost:8083/arbitrage/health | jq

# Oportunidades detectadas
curl -s http://localhost:8083/arbitrage/latest | jq

# Actuator
curl -s http://localhost:8083/actuator/health | jq
```

**Qué validar en `/arbitrage/health`:**

- `cachedExchanges` contiene los exchanges activos (ej. `BINANCE`, `KRAKEN`, `COINBASE`)
- `cachedExchangeCount` coincide con el número de exchanges con ticker en cache
- `supportedExchanges` lista los exchanges con fee configurado
- `detectedOpportunities` > 0 cuando hay spread favorable
- `lastTickerReceivedAt` y `lastOpportunityDetectedAt` recientes
- `subscribedTopic`: `market.ticker`
- `publishTopic`: `arbitrage.opportunity`

**Combinaciones con 3 exchanges (6 direcciones):**

- BINANCE → KRAKEN, BINANCE → COINBASE
- KRAKEN → BINANCE, KRAKEN → COINBASE
- COINBASE → BINANCE, COINBASE → KRAKEN

---

## execution-simulator-service

**Objetivo:** Consumir oportunidades desde `arbitrage.opportunity`, validar balances en wallets ficticias, simular compra/venta cross-exchange entre **Binance**, **Kraken** y **Coinbase**, calcular P&L acumulado, guardar historial en memoria y publicar cada trade en `trade.simulated`. Expone endpoints REST para la UI, operaciones administrativas (reset, depósitos, retiros y actualización de balances) y un **endpoint de demo** para inyectar oportunidades sin depender del mercado real.

**Package base:** `com.synapsesai.execution.simulator`

**Exchanges y quote assets (configurables en `application.yml`):**

| Exchange | Símbolo | Quote asset | Fee demo (default) |
|---|---|---|---|
| BINANCE | BTCUSDT | USDT | 0.001 |
| KRAKEN | BTCUSD | USD | 0.001 |
| COINBASE | BTCUSD | USD | 0.0012 |

Los exchanges se cargan dinámicamente desde `simulation.wallets` y `simulation.quote-assets`; agregar uno nuevo no requiere cambios de código, solo configuración.

**Wallets iniciales (por defecto):**

| Exchange | BTC | Quote |
|---|---|---|
| BINANCE | 2.0 | 100,000 USDT |
| KRAKEN | 2.0 | 100,000 USD |
| COINBASE | 2.0 | 100,000 USD |

**Configuración (`application.yml`):**

```yaml
simulation:
  base-symbol: BTC
  quote-assets:
    BINANCE: USDT
    KRAKEN: USD
    COINBASE: USD
  max-trades-in-memory: 200
  valuation:
    btc-price-usd: 74000
  demo:
    default-fee:
      BINANCE: 0.001
      KRAKEN: 0.001
      COINBASE: 0.0012
  wallets:
    BINANCE:
      BTC: 2.0
      USDT: 100000
    KRAKEN:
      BTC: 2.0
      USD: 100000
    COINBASE:
      BTC: 2.0
      USD: 100000
```

**Flujo de simulación:**

```mermaid
flowchart TD
    O[arbitrage.opportunity] --> Sub[ArbitrageOpportunitySubscriber]
    Demo[POST /simulation/test/opportunity] --> DemoSvc[DemoOpportunityService]
    DemoSvc --> Sim[SimulationService]
    Sub --> Sim
    Sim --> V1{status = DETECTED?}
    V1 -->|No| Reject[REJECTED]
    V1 -->|Sí| V2{netProfit > 0?}
    V2 -->|No| Reject
    V2 -->|Sí| V3{¿Balances suficientes?}
    V3 -->|No| Reject
    V3 -->|Sí| Exec[EXECUTED]
    Exec --> Wallet[WalletService.applyExecution]
    Exec --> Cache[TradeCache]
    Exec --> Pub[PUBLISH trade.simulated]
    Reject --> Cache
    Reject --> Pub
```

**Reglas de ejecución:**

- **Compra:** resuelve el quote asset desde `simulation.quote-assets` usando `buyExchange` (BINANCE → USDT, KRAKEN/COINBASE → USD). Valida `buyTotalCost = buyPrice × volume + buyFee` y debita el quote asset del exchange de compra.
- **Venta:** valida BTC suficiente en `sellExchange`, debita BTC y acredita `sellPrice × volume - sellFee` en el quote asset del exchange de venta.
- **Rechazo:** si no hay balance o `netProfit ≤ 0`, el trade queda `REJECTED` en el body (HTTP 200), sin error 500.

### Endpoints REST — consulta

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/simulation/trades` | Todos los trades simulados |
| GET | `/simulation/trades/executed` | Solo trades ejecutados |
| GET | `/simulation/trades/rejected` | Solo trades rechazados |
| GET | `/simulation/wallets` | Balances actuales de wallets |
| GET | `/simulation/pnl` | Métricas P&L acumuladas |
| GET | `/simulation/dashboard` | Dashboard unificado para UI |
| GET | `/simulation/health` | Estado del servicio |
| GET | `/actuator/health` | Health de Spring Actuator |

### Endpoints REST — administración y demo

| Método | Ruta | Descripción |
|---|---|---|
| POST | `/simulation/reset` | Reinicia trades, P&L, wallets y métricas internas |
| POST | `/simulation/wallets` | Actualiza balance absoluto de una wallet |
| POST | `/simulation/wallets/bulk` | Actualiza múltiples wallets en una sola petición |
| POST | `/simulation/wallets/deposit` | Suma fondos a una wallet existente |
| POST | `/simulation/wallets/withdraw` | Resta fondos (400 si balance insuficiente) |
| POST | `/simulation/test/opportunity` | Inyecta una oportunidad manual y devuelve el `SimulatedTrade` resultante |

### Endpoint demo (`POST /simulation/test/opportunity`)

Permite generar trades simulados sin esperar oportunidades reales desde Redis. Reutiliza `SimulationService` con la misma lógica de validación y ejecución que el subscriber de `arbitrage.opportunity`.

**Request completo (todos los campos):**

```json
{
  "buyExchange": "COINBASE",
  "sellExchange": "BINANCE",
  "baseSymbol": "BTC",
  "buySymbol": "BTCUSD",
  "sellSymbol": "BTCUSDT",
  "buyPrice": 73500,
  "sellPrice": 73800,
  "volume": 0.05,
  "buyFee": 3.675,
  "sellFee": 3.69,
  "totalFees": 7.365,
  "netProfit": 7.635
}
```

**Request simplificado (campos calculados automáticamente):**

```json
{
  "buyExchange": "COINBASE",
  "sellExchange": "BINANCE",
  "buyPrice": 73500,
  "sellPrice": 73800,
  "volume": 0.05
}
```

Si faltan campos opcionales, `DemoOpportunityService` completa:

| Campo | Valor por defecto |
|---|---|
| `baseSymbol` | `BTC` (desde `simulation.base-symbol`) |
| `buySymbol` / `sellSymbol` | Construidos según exchange: BINANCE → `BTCUSDT`, KRAKEN/COINBASE → `BTCUSD` |
| `buyFee` / `sellFee` | `notional × simulation.demo.default-fee` del exchange |
| `totalFees` | `buyFee + sellFee` |
| `grossProfit` | `(sellPrice - buyPrice) × volume` |
| `netProfit` | `grossProfit - totalFees` |
| `status` | `DETECTED` |
| `detectedAt` | `Instant.now()` |
| `id` | `UUID.randomUUID()` |

**Validaciones del request:**

- `buyExchange` y `sellExchange` requeridos y distintos
- `buyPrice`, `sellPrice` y `volume` requeridos y `> 0`

**Respuesta:** el `SimulatedTrade` creado (`EXECUTED` o `REJECTED`). Si no hay balance suficiente, el status es `REJECTED` en el body (no error 500).

### Respuesta del dashboard (`GET /simulation/dashboard`)

Retorna un payload optimizado para frontend con máximo **20 trades recientes** ordenados por fecha descendente:

```json
{
  "wallets": [],
  "pnl": {},
  "lastTrades": [],
  "summary": {
    "totalWalletValueUsd": 0,
    "activeOpportunities": 0,
    "executedTrades": 0,
    "rejectedTrades": 0,
    "winRate": 0,
    "updatedAt": "2026-05-29T..."
  }
}
```

| Campo | Descripción |
|---|---|
| `wallets` | Balances actuales de todos los exchanges |
| `pnl` | Métricas P&L acumuladas (`totalTrades`, `totalNetProfit`, etc.) |
| `lastTrades` | Hasta 20 trades más recientes |
| `summary.totalWalletValueUsd` | USD + USDT + (BTC total × `simulation.valuation.btc-price-usd`) |
| `summary.activeOpportunities` | Oportunidades consumidas desde Redis |
| `summary.executedTrades` | Trades ejecutados |
| `summary.rejectedTrades` | Trades rechazados |
| `summary.winRate` | Porcentaje ejecutados / total |

### Curls de verificación — consulta

```bash
# Health — contadores y timestamps
curl -s http://localhost:8084/simulation/health | jq

# Todos los trades
curl -s http://localhost:8084/simulation/trades | jq

# Solo ejecutados
curl -s http://localhost:8084/simulation/trades/executed | jq

# Solo rechazados
curl -s http://localhost:8084/simulation/trades/rejected | jq

# Balances de wallets ficticias
curl -s http://localhost:8084/simulation/wallets | jq

# Métricas P&L
curl -s http://localhost:8084/simulation/pnl | jq

# Dashboard completo para UI
curl -s http://localhost:8084/simulation/dashboard | jq

# Actuator
curl -s http://localhost:8084/actuator/health | jq
```

### Curls de verificación — administración y demo

```bash
# Reset completo (trades, P&L, wallets y métricas)
curl -s -X POST http://localhost:8084/simulation/reset | jq

# Actualizar balance absoluto
curl -s -X POST http://localhost:8084/simulation/wallets \
  -H "Content-Type: application/json" \
  -d '{"exchange":"BINANCE","asset":"USDT","balance":50000}' | jq

# Actualización bulk de wallets (incluye Coinbase)
curl -s -X POST http://localhost:8084/simulation/wallets/bulk \
  -H "Content-Type: application/json" \
  -d '[
    {"exchange":"BINANCE","asset":"BTC","balance":2},
    {"exchange":"BINANCE","asset":"USDT","balance":100000},
    {"exchange":"KRAKEN","asset":"BTC","balance":2},
    {"exchange":"KRAKEN","asset":"USD","balance":100000},
    {"exchange":"COINBASE","asset":"BTC","balance":2},
    {"exchange":"COINBASE","asset":"USD","balance":100000}
  ]' | jq

# Depósito (suma al balance existente)
curl -s -X POST http://localhost:8084/simulation/wallets/deposit \
  -H "Content-Type: application/json" \
  -d '{"exchange":"BINANCE","asset":"USDT","amount":10000}' | jq

# Retiro (400 si no hay fondos suficientes)
curl -s -X POST http://localhost:8084/simulation/wallets/withdraw \
  -H "Content-Type: application/json" \
  -d '{"exchange":"BINANCE","asset":"USDT","amount":5000}' | jq

# Oportunidad demo: compra en Coinbase, venta en Binance
curl -s -X POST http://localhost:8084/simulation/test/opportunity \
  -H "Content-Type: application/json" \
  -d '{
    "buyExchange": "COINBASE",
    "sellExchange": "BINANCE",
    "buyPrice": 73500,
    "sellPrice": 73800,
    "volume": 0.05
  }' | jq
```

### Flujo de prueba manual (demo)

Secuencia recomendada para validar Coinbase y el endpoint demo sin depender del pipeline Redis:

```bash
# 1. Reset
curl -s -X POST http://localhost:8084/simulation/reset | jq

# 2. Cargar wallets con los tres exchanges
curl -s -X POST http://localhost:8084/simulation/wallets/bulk \
  -H "Content-Type: application/json" \
  -d '[
    {"exchange":"BINANCE","asset":"BTC","balance":2},
    {"exchange":"BINANCE","asset":"USDT","balance":100000},
    {"exchange":"KRAKEN","asset":"BTC","balance":2},
    {"exchange":"KRAKEN","asset":"USD","balance":100000},
    {"exchange":"COINBASE","asset":"BTC","balance":2},
    {"exchange":"COINBASE","asset":"USD","balance":100000}
  ]' | jq

# 3. Inyectar oportunidad demo
curl -s -X POST http://localhost:8084/simulation/test/opportunity \
  -H "Content-Type: application/json" \
  -d '{"buyExchange":"COINBASE","sellExchange":"BINANCE","buyPrice":73500,"sellPrice":73800,"volume":0.05}' | jq

# 4. Verificar dashboard
curl -s http://localhost:8084/simulation/dashboard | jq
```

**Resultado esperado:** trade `EXECUTED`, wallets actualizadas (USD debitado en COINBASE, BTC debitado en BINANCE, etc.), P&L y `lastTrades` reflejados en el dashboard.

**Respuesta del reset:**

```json
{
  "status": "RESET_COMPLETED",
  "timestamp": "2026-05-29T..."
}
```

**Validaciones en endpoints administrativos:**

- Balances no pueden ser negativos
- Depósitos y retiros requieren `amount > 0`
- Retiros con fondos insuficientes responden **400** sin afectar la simulación en curso
- Exchange debe existir en `simulation.wallets` o `simulation.quote-assets` (`BINANCE`, `KRAKEN`, `COINBASE`)

**Qué validar en `/simulation/health`:**

- `supportedExchanges`: lista de exchanges configurados (ej. `BINANCE`, `KRAKEN`, `COINBASE`)
- `quoteAssets`: mapa exchange → quote asset (ej. `BINANCE` → `USDT`, `COINBASE` → `USD`)
- `consumedOpportunities`, `executedTrades`, `rejectedTrades` incrementan según actividad
- `subscribedTopic`: `arbitrage.opportunity`
- `publishTopic`: `trade.simulated`

**Qué validar:**

| Endpoint | Señal de éxito |
|---|---|
| `/simulation/health` | `supportedExchanges` incluye los 3 exchanges; `consumedOpportunities` aumenta |
| `/simulation/test/opportunity` | Retorna `SimulatedTrade` con `EXECUTED` o `REJECTED` |
| `/simulation/trades` | Trades con `EXECUTED` o `REJECTED` |
| `/simulation/wallets` | Balances cambian tras ejecuciones o admin |
| `/simulation/pnl` | `totalNetProfit` refleja trades ejecutados |
| `/simulation/dashboard` | `summary` y `lastTrades` actualizados en tiempo real |
| `/simulation/reset` | Trades vacíos, wallets restauradas, contadores en cero |
| Redis `trade.simulated` | JSON por cada trade simulado |

---

## whatsapp-approval-service

**Objetivo:** Interceptar oportunidades de arbitraje desde Redis, enviar notificación WhatsApp al operador autorizado vía Evolution API, procesar respuestas SI/NO y publicar `trade.approved` o `trade.rejected`.

**Package base:** `com.synapsesai.whatsapp.approval`

**Flujo interno:**

```mermaid
flowchart LR
    Redis1[(arbitrage.opportunity)] --> Sub[ArbitrageOpportunitySubscriber]
    Sub --> Svc[ApprovalService]
    Svc --> Cache[ApprovalCache]
    Svc --> Evo[EvolutionApiClient]
    Evo --> EAPI[Evolution API :8080]
    EAPI --> WA[WhatsApp operador]
    WA --> EAPI
    EAPI --> Webhook[POST /webhook/evolution]
    Webhook --> Svc
    Svc --> Pub[TradeDecisionPublisher]
    Pub --> Redis2[(trade.approved / trade.rejected)]
```

### Endpoints REST

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/approval/health` | Estado, contadores y topics Redis |
| GET | `/approval/pending` | Solicitudes pendientes de respuesta |
| GET | `/approval/audit` | Historial completo en memoria |
| GET | `/approval/audit/{opportunityId}` | Detalle por oportunidad |
| POST | `/approval/manual/{opportunityId}/approve` | Aprobar sin WhatsApp (testing) |
| POST | `/approval/manual/{opportunityId}/reject` | Rechazar sin WhatsApp (testing) |
| POST | `/approval/clear` | Limpiar cache en memoria |
| POST | `/webhook/evolution` | Webhook de Evolution API (interno) |

### Curls de verificación

```bash
# Health
curl -s http://localhost:8086/approval/health | jq

# Pendientes
curl -s http://localhost:8086/approval/pending | jq

# Aprobar manualmente (sin WhatsApp)
curl -X POST http://localhost:8086/approval/manual/{opportunityId}/approve
```

**Qué validar en `/approval/health`:**

- `subscribedTopic`: `arbitrage.opportunity`
- `approvedTopic` / `rejectedTopic`: `trade.approved` / `trade.rejected`
- `lastOpportunityReceivedAt` con timestamp reciente (si hay arbitraje activo)
- `lastWebhookReceivedAt` con timestamp reciente (tras responder por WhatsApp)

### Configuración

| Variable / propiedad | Descripción |
|---|---|
| `EVOLUTION_BASE_URL` | URL de Evolution API (`http://evolution-api:8080` en Docker) |
| `EVOLUTION_API_KEY` | API key compartida con Evolution |
| `EVOLUTION_INSTANCE_NAME` | Instancia WhatsApp (`crypto-arbitrage`) |
| `APPROVAL_AUTHORIZED_PHONE` | Teléfono E.164 sin `+` del operador |
| `approval.expiration-minutes` | Expiración de solicitudes (default: 5 min) |

Guía WhatsApp completa: [docs/evolution-api-whatsapp.md](./docs/evolution-api-whatsapp.md)

---

## Verificación end-to-end

Script rápido para comprobar que todo el pipeline responde:

```bash
echo "=== Binance ==="   && curl -s http://localhost:8081/market-data/health | jq '{service, connected, publishedMessages}'
echo "=== Kraken ==="    && curl -s http://localhost:8082/market-data/health | jq '{service, connected, publishedMessages}'
echo "=== Coinbase ==="  && curl -s http://localhost:8085/market-data/health | jq '{service, connected, publishedMessages}'
echo "=== Arbitrage ===" && curl -s http://localhost:8083/arbitrage/health | jq '{cachedExchanges, cachedExchangeCount, supportedExchanges, detectedOpportunities, lastOpportunityDetectedAt}'
echo "=== Simulator ===" && curl -s http://localhost:8084/simulation/health | jq '{supportedExchanges, quoteAssets, consumedOpportunities, executedTrades, rejectedTrades}'
echo "=== Dashboard ==="  && curl -s http://localhost:8084/simulation/dashboard | jq '{summary, walletCount: (.wallets | length), tradeCount: (.lastTrades | length)}'
echo "=== Approval ==="   && curl -s http://localhost:8086/approval/health | jq '{service, pendingApprovals, totalRequests}'
```

### Orden de arranque recomendado

**Con Docker Compose:** `docker compose up --build` respeta `depends_on` automáticamente.

**Desarrollo local (Maven):**

1. Redis
2. Evolution API + PostgreSQL *(si usas aprobación WhatsApp)*
3. market-data-binance-service
4. market-data-kraken-service
5. market-data-coinbase-service
6. arbitrage-engine-service *(espera tickers de al menos 2 exchanges)*
7. whatsapp-approval-service *(si `SIMULATION_APPROVAL_REQUIRED=true`)*
8. execution-simulator-service

### Logs clave

| Servicio | Log | Significado |
|---|---|---|
| market-data-* | `[TICKER][BINANCE\|KRAKEN\|COINBASE][...]` | Ticker recibido y cacheado |
| arbitrage-engine | `[TICKER][EXCHANGE][SYMBOL]` | Ticker consumido desde Redis |
| arbitrage-engine | `[ARBITRAGE][DETECTED]` | Oportunidad rentable encontrada |
| execution-simulator | `[OPPORTUNITY][RECEIVED]` | Oportunidad consumida desde Redis |
| execution-simulator | `[DEMO][OPPORTUNITY]` | Oportunidad inyectada vía endpoint demo |
| execution-simulator | `[TRADE][EXECUTED]` | Simulación exitosa |
| execution-simulator | `[TRADE][REJECTED]` | Rechazada (balance, profit, etc.) |
| execution-simulator | `[WALLET][UPDATED/DEPOSIT/WITHDRAW]` | Cambio administrativo de balance |
| execution-simulator | `[SIMULATION][RESET]` | Reset completo de simulación |
| whatsapp-approval | `[APPROVAL][OPPORTUNITY_RECEIVED]` | Oportunidad recibida desde Redis |
| whatsapp-approval | `[WHATSAPP][SENT]` | Mensaje enviado al operador |
| whatsapp-approval | `[APPROVAL][APPROVED/REJECTED/EXPIRED]` | Decisión procesada |

---

## Estructura del repositorio

```
coding-challenge-mexico/
├── docker-compose.yml              # Stack completo (Redis, Evolution, microservicios)
├── .env.example                    # Variables de entorno (copiar a .env)
├── docs/                           # Guías operativas
│   ├── README.md                   # Índice de documentación
│   ├── docker-compose.md
│   ├── evolution-api-whatsapp.md
│   └── variables-de-entorno.md
├── scripts/
│   ├── setup-evolution.sh          # Crear instancia + webhook WhatsApp
│   └── health-check.sh             # Validar todos los servicios
├── market-data-binance-service/    # :8081 + Dockerfile
├── market-data-kraken-service/     # :8082 + Dockerfile
├── market-data-coinbase-service/   # :8085 + Dockerfile
├── arbitrage-engine-service/       # :8083 + Dockerfile
├── execution-simulator-service/    # :8084 + Dockerfile
└── whatsapp-approval-service/      # :8086 + Dockerfile
```

Cada microservicio es un proyecto Maven independiente con su propio `./mvnw` y `Dockerfile`.

---

## Notas

- Los servicios **no ejecutan órdenes reales** en exchanges; la ejecución es simulada en memoria.
- Los caches de microservicios Spring se pierden al reiniciar; Evolution API persiste sesión WhatsApp en volúmenes Docker.
- Con `SIMULATION_APPROVAL_REQUIRED=true` (default), el simulador **solo ejecuta trades aprobados** vía WhatsApp o endpoint manual.
- Los topics Redis son configurables vía `application.yml` / `application.yaml` de cada servicio.
- El motor de arbitraje compara dinámicamente cualquier exchange que publique en `market.ticker`; los fees se configuran por exchange en `arbitrage.fee`.
- El simulador resuelve exchanges y quote assets desde `simulation.wallets` y `simulation.quote-assets`; `POST /simulation/test/opportunity` permite pruebas manuales.
- Redis DB 0: Pub/Sub microservicios. Redis DB 1: cache Evolution API (prefijo `evolution_crypto_arbitrage`).
- Si no tienes `jq` instalado, omite `| jq` en los curls; la respuesta será JSON crudo.

---

## Explicación del proyecto

Este repositorio implementa el **Coding Challenge México**: un sistema de arbitraje Bitcoin con arquitectura de microservicios, aprobación humana por WhatsApp y un dashboard web para monitorear oportunidades, trades simulados y métricas de P&L.

**Flujo resumido:**

1. Los servicios de **market data** consumen precios en tiempo real (WebSocket) de Binance, Kraken y Coinbase.
2. El **motor de arbitraje** detecta spreads rentables entre exchanges y publica oportunidades en Redis.
3. El servicio de **WhatsApp** notifica al operador y espera respuesta (`SI {id}` / `NO {id}`).
4. El **simulador** ejecuta o rechaza el trade según la aprobación, actualizando wallets ficticias y el dashboard.

Para una guía más detallada — contexto del reto, decisiones de diseño, despliegue en producción, flujos de prueba y notas operativas — consulta la documentación extendida en Notion (enlace abajo).

---

## 📖 Documentación completa en Notion

> **Sitio del proyecto (Coding Challenge México)**  
> Guía extendida con explicación del reto, arquitectura, deploy y uso del sistema.
>
> 👉 **[https://aarmentah.notion.site/CODING-CHALLENGE-MEXICO-36f7ec9ee1cb805a8adce21de0acd552](https://aarmentah.notion.site/CODING-CHALLENGE-MEXICO-36f7ec9ee1cb805a8adce21de0acd552)**
