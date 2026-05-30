# Arquitectura — Sistema de Arbitraje Bitcoin

Diagrama completo de la solución: exchanges, microservicios, infraestructura Docker, Redis Pub/Sub, WhatsApp y flujos de aprobación.

---

## 1. Vista general del sistema

```mermaid
flowchart TB
    subgraph External["🌐 Externo"]
        BIN["Binance WebSocket<br/>btcusdt@bookTicker"]
        KRA["Kraken WebSocket<br/>BTC/USD ticker"]
        COB["Coinbase WebSocket<br/>BTC-USD ticker"]
        OP["📱 Operador WhatsApp<br/>APPROVAL_AUTHORIZED_PHONE"]
        UI["🖥️ Frontend / curl<br/>(futuro)"]
    end

    subgraph Docker["🐳 Docker Compose — red crypto-arbitrage-net"]

        subgraph MarketData["Ingesta de mercado"]
            MDB["market-data-binance-service<br/>:8081"]
            MDK["market-data-kraken-service<br/>:8082"]
            MDC["market-data-coinbase-service<br/>:8085"]
        end

        subgraph Core["Motor de negocio"]
            AE["arbitrage-engine-service<br/>:8083"]
            WA["whatsapp-approval-service<br/>:8086"]
            ES["execution-simulator-service<br/>:8084"]
        end

        subgraph Infra["Infraestructura"]
            REDIS[("Redis :6379<br/>DB 0 Pub/Sub<br/>DB 1 Evolution cache")]
            EVO["Evolution API :8080<br/>instancia crypto-arbitrage"]
            PG[("PostgreSQL :5432<br/>host :5433<br/>evolution DB")]
        end
    end

    BIN -->|WSS| MDB
    KRA -->|WSS| MDK
    COB -->|WSS| MDC

    MDB -->|PUBLISH| T1["market.ticker"]
    MDK -->|PUBLISH| T1
    MDC -->|PUBLISH| T1
    T1 --> REDIS

    REDIS -->|SUBSCRIBE| AE
    AE -->|PUBLISH| T2["arbitrage.opportunity"]
    T2 --> REDIS

    REDIS -->|SUBSCRIBE| WA
    WA -->|POST sendText| EVO
    EVO <-->|WhatsApp Baileys| OP
    EVO -->|webhook MESSAGES_UPSERT| WA

    WA -->|PUBLISH| T3["trade.approved"]
    WA -->|PUBLISH| T4["trade.rejected"]
    T3 --> REDIS
    T4 --> REDIS

    REDIS -->|SUBSCRIBE trade.approved| ES
    ES -->|PUBLISH| T5["trade.simulated"]
    T5 --> REDIS

    EVO --- PG
    EVO --- REDIS

    MDB -.->|REST| UI
    MDK -.->|REST| UI
    MDC -.->|REST| UI
    AE -.->|REST| UI
    WA -.->|REST| UI
    ES -.->|REST dashboard| UI

    style T1 fill:#e3f2fd,stroke:#1565c0
    style T2 fill:#fff3e0,stroke:#ef6c00
    style T3 fill:#e8f5e9,stroke:#2e7d32
    style T4 fill:#ffebee,stroke:#c62828
    style T5 fill:#f3e5f5,stroke:#6a1b9a
```

---

## 2. Contenedores Docker y dependencias

```mermaid
flowchart BT
    subgraph Volumes["Volúmenes persistentes"]
        V1["evolution_instances<br/>Sesión WhatsApp"]
        V2["evolution_postgres_data<br/>DB Evolution"]
    end

    subgraph Layer0["Capa base"]
        REDIS["crypto-arbitrage-redis<br/>redis:7.2-alpine :6379"]
        PG["crypto-arbitrage-evolution-postgres<br/>postgres:15-alpine :5433"]
    end

    subgraph Layer1["Capa Evolution"]
        EVO["crypto-arbitrage-evolution-api<br/>evoapicloud/evolution-api :8080"]
    end

    subgraph Layer2["Capa market-data"]
        MDB["market-data-binance :8081"]
        MDK["market-data-kraken :8082"]
        MDC["market-data-coinbase :8085"]
    end

    subgraph Layer3["Capa procesamiento"]
        AE["arbitrage-engine :8083"]
        WA["whatsapp-approval :8086"]
    end

    subgraph Layer4["Capa simulación"]
        ES["execution-simulator :8084"]
    end

    REDIS --> EVO
    PG --> EVO
    V1 -.-> EVO
    V2 -.-> PG

    REDIS --> MDB
    REDIS --> MDK
    REDIS --> MDC

    REDIS --> AE
    MDB --> AE
    MDK --> AE
    MDC --> AE

    REDIS --> WA
    EVO --> WA

    REDIS --> ES
    WA --> ES
```

---

## 3. Pipeline de datos (Redis Pub/Sub)

```mermaid
flowchart LR
    subgraph Producers["Productores"]
        P1["market-data-binance"]
        P2["market-data-kraken"]
        P3["market-data-coinbase"]
        P4["arbitrage-engine"]
        P5["whatsapp-approval"]
        P6["execution-simulator"]
    end

    subgraph Topics["Topics Redis"]
        direction TB
        T1["market.ticker"]
        T2["arbitrage.opportunity"]
        T3["trade.approved"]
        T4["trade.rejected"]
        T5["trade.simulated"]
    end

    subgraph Consumers["Consumidores"]
        C1["arbitrage-engine"]
        C2["whatsapp-approval"]
        C3["execution-simulator"]
        C4["UI / monitoreo"]
    end

    P1 & P2 & P3 --> T1
    T1 --> C1

    P4 --> T2
    T2 --> C2

    P5 --> T3 & T4
    T3 --> C3
    T4 --> C3

    P6 --> T5
    T5 --> C4
```

| Topic | Payload | Cuándo se emite |
|---|---|---|
| `market.ticker` | `MarketTicker` | Cada tick de precio normalizado |
| `arbitrage.opportunity` | `ArbitrageOpportunity` | Spread rentable detectado |
| `trade.approved` | `ArbitrageOpportunity` | Operador responde SI / manual approve |
| `trade.rejected` | `RejectedTradePayload` | Operador responde NO / expira / manual reject |
| `trade.simulated` | `SimulatedTrade` | Simulación ejecutada o rechazada |

---

## 4. Flujo end-to-end (secuencia completa)

```mermaid
sequenceDiagram
    autonumber
    participant EX as Exchanges WS
    participant MD as market-data-*
    participant R as Redis
    participant AE as arbitrage-engine
    participant WA as whatsapp-approval
    participant EVO as Evolution API
    participant OP as Operador 📱
    participant ES as execution-simulator

    Note over EX,MD: Fase 1 — Ingesta de precios
    EX->>MD: Tick bid/ask en tiempo real
    MD->>MD: Normalizar → MarketTicker
    MD->>R: PUBLISH market.ticker

    Note over R,AE: Fase 2 — Detección de arbitraje
    R->>AE: SUBSCRIBE market.ticker
    AE->>AE: Comparar exchanges (all vs all)<br/>Calcular fees y net profit
    AE->>R: PUBLISH arbitrage.opportunity

    Note over R,OP: Fase 3 — Aprobación humana
    R->>WA: SUBSCRIBE arbitrage.opportunity
    WA->>WA: Crear ApprovalRequest<br/>status=WAITING_APPROVAL
    WA->>EVO: POST /message/sendText/crypto-arbitrage
    EVO->>OP: WhatsApp: "Responde SI {id} / NO {id}"
    OP->>EVO: Mensaje "SI abc-123"
    EVO->>WA: POST /webhook/evolution
    WA->>WA: Validar teléfono autorizado<br/>Parsear SI/NO + opportunityId
    WA->>R: PUBLISH trade.approved

    Note over R,ES: Fase 4 — Simulación de ejecución
    R->>ES: SUBSCRIBE trade.approved
    ES->>ES: Validar wallets ficticias<br/>Simular compra + venta
    ES->>R: PUBLISH trade.simulated
```

---

## 5. WhatsApp — dos roles de teléfono

```mermaid
flowchart LR
    subgraph Evolution["Evolution API :8080"]
        INST["Instancia crypto-arbitrage<br/>WhatsApp Baileys"]
    end

    subgraph Config["Configuración"]
        ENV[".env<br/>APPROVAL_AUTHORIZED_PHONE"]
        QR["instance/connect<br/>QR scan"]
    end

    BOT["📱 Celular BOT<br/>(escanea QR)"]
    OPER["📱 Celular OPERADOR<br/>(recibe alertas)"]

    QR -->|Enrolar| BOT
    BOT --- INST
    ENV -->|Destinatario sendText| OPER

    INST -->|Envía alerta| OPER
    OPER -->|Responde SI/NO| INST
    INST -->|Webhook| WA["whatsapp-approval :8086<br/>/webhook/evolution"]

    style BOT fill:#e8f5e9
    style OPER fill:#fff3e0
```

| Rol | Configuración | Puede ser el mismo celular |
|---|---|---|
| **Bot** (envía/recibe vía Baileys) | Evolution `instance/create` + QR | Sí (pruebas) |
| **Operador** (recibe alertas, aprueba) | `.env` → `APPROVAL_AUTHORIZED_PHONE` | Sí (pruebas) |

---

## 6. Modos del execution-simulator

```mermaid
flowchart TB
    OPP["arbitrage.opportunity"]

    OPP --> WA["whatsapp-approval"]
    WA --> DEC{Decisión}
    DEC -->|SI| APP["trade.approved"]
    DEC -->|NO / expira| REJ["trade.rejected"]

    APP --> ES["execution-simulator<br/>TradeApprovedSubscriber"]
    REJ --> ES2["execution-simulator<br/>TradeRejectedSubscriber"]

    ES --> SIM["Simular trade"]
    SIM --> OUT["trade.simulated"]

    OPP -.->|SIMULATION_APPROVAL_REQUIRED=false| ES3["execution-simulator<br/>ArbitrageOpportunitySubscriber"]
    ES3 --> SIM

    style ES fill:#c8e6c9
    style ES3 fill:#ffe0b2
```

| `SIMULATION_APPROVAL_REQUIRED` | Flujo |
|---|---|
| `true` (default) | Oportunidad → WhatsApp → `trade.approved` → simulación |
| `false` | Oportunidad → simulación directa (sin WhatsApp) |

---

## 7. API REST por servicio

```mermaid
flowchart TB
    subgraph :8081["market-data-binance"]
        A1["GET /market-data/health"]
        A2["GET /market-data/latest"]
    end

    subgraph :8082["market-data-kraken"]
        B1["GET /market-data/health"]
        B2["GET /market-data/latest"]
    end

    subgraph :8085["market-data-coinbase"]
        C1["GET /market-data/health"]
        C2["GET /market-data/latest"]
    end

    subgraph :8083["arbitrage-engine"]
        D1["GET /arbitrage/health"]
        D2["GET /arbitrage/opportunities"]
    end

    subgraph :8086["whatsapp-approval"]
        E1["GET /approval/health"]
        E2["GET /approval/pending"]
        E3["POST /approval/manual/{id}/approve"]
        E4["POST /webhook/evolution"]
    end

    subgraph :8084["execution-simulator"]
        F1["GET /simulation/dashboard"]
        F2["GET /simulation/health"]
        F3["GET /simulation/trades"]
        F4["POST /simulation/test/opportunity"]
        F5["POST /simulation/reset"]
    end

    subgraph :8080["Evolution API"]
        G1["POST /instance/create"]
        G2["GET /instance/connect/{name}"]
        G3["POST /webhook/set/{name}"]
        G4["POST /message/sendText/{name}"]
    end
```

---

## 8. Stack tecnológico completo

### 8.1 Mapa de tecnologías por capa

```mermaid
flowchart TB
    subgraph L1["Capa 1 — Fuentes de datos externas"]
        BIN_WS["Binance WebSocket API<br/>wss://stream.binance.com<br/>btcusdt@bookTicker"]
        KRA_WS["Kraken WebSocket API v2<br/>wss://ws.kraken.com<br/>ticker BTC/USD"]
        COB_WS["Coinbase Advanced Trade WS<br/>wss://advanced-trade-ws.coinbase.com<br/>channel ticker"]
        WA_EXT["WhatsApp<br/>vía Baileys protocol"]
    end

    subgraph L2["Capa 2 — Microservicios Spring Boot 3.5.14"]
        direction TB
        subgraph SB_Core["Framework común (6 servicios)"]
            JAVA["☕ Java 21<br/>Eclipse Temurin"]
            SB["Spring Boot 3.5.14"]
            WF["Spring WebFlux<br/>REST reactivo"]
            REACTOR["Project Reactor<br/>Mono / Flux"]
            REDIS_R["Spring Data Redis Reactive<br/>Pub/Sub"]
            JACK["Jackson<br/>JSON serialización"]
            LOMBOK["Lombok<br/>boilerplate"]
            VALID["Spring Validation<br/>Bean Validation"]
            ACTUATOR["Spring Actuator<br/>health / metrics"]
            WEBCLIENT["WebClient<br/>cliente HTTP reactivo"]
            JUNIT["JUnit 5 + reactor-test<br/>tests"]
        end

        subgraph SVC["Servicios"]
            S1["market-data-binance :8081"]
            S2["market-data-kraken :8082"]
            S3["market-data-coinbase :8085"]
            S4["arbitrage-engine :8083"]
            S5["whatsapp-approval :8086"]
            S6["execution-simulator :8084"]
        end
    end

    subgraph L3["Capa 3 — Mensajería y estado"]
        REDIS["Redis 7.2-alpine<br/>Pub/Sub DB 0<br/>Cache Evolution DB 1"]
        TOPICS["Topics:<br/>market.ticker · arbitrage.opportunity<br/>trade.approved · trade.rejected<br/>trade.simulated"]
    end

    subgraph L4["Capa 4 — WhatsApp e integraciones"]
        EVO["Evolution API latest<br/>Node.js / TypeScript<br/>evoapicloud/evolution-api"]
        BAILEYS["WhatsApp Baileys<br/>integración WHATSAPP-BAILEYS"]
        PG["PostgreSQL 15-alpine<br/>persistencia Evolution"]
    end

    subgraph L5["Capa 5 — Build y despliegue"]
        MVN["Apache Maven<br/>+ Maven Wrapper mvnw"]
        DOCKER["Docker<br/>multi-stage Dockerfile"]
        TEMURIN["eclipse-temurin:21<br/>JDK build · JRE runtime"]
        COMPOSE["Docker Compose v2<br/>crypto-arbitrage-net"]
        ENV[".env<br/>variables de entorno"]
        BASH["Bash scripts<br/>setup-evolution.sh · health-check.sh"]
    end

    subgraph L6["Capa 6 — Consumo (futuro)"]
        UI["Frontend<br/>(pendiente)"]
        CURL["curl / jq<br/>validación manual"]
    end

    BIN_WS --> S1
    KRA_WS --> S2
    COB_WS --> S3

    SB_Core --> SVC
    S1 & S2 & S3 & S4 & S5 & S6 --> REDIS
    REDIS --- TOPICS

    S5 --> EVO
    EVO --> BAILEYS
    WA_EXT <--> BAILEYS
    EVO --> PG
    EVO --> REDIS

    MVN --> DOCKER
    TEMURIN --> DOCKER
    DOCKER --> COMPOSE
    ENV --> COMPOSE
    COMPOSE --> SVC
    COMPOSE --> REDIS
    COMPOSE --> EVO
    COMPOSE --> PG

    SVC -.-> CURL
    SVC -.-> UI

    style JAVA fill:#f89820,color:#000
    style SB fill:#6db33f,color:#000
    style REDIS fill:#d82c20,color:#fff
    style PG fill:#336791,color:#fff
    style EVO fill:#25d366,color:#000
    style DOCKER fill:#2496ed,color:#fff
    style COMPOSE fill:#2496ed,color:#fff
```

### 8.2 Mindmap — todas las tecnologías

```mermaid
mindmap
  root((Stack<br/>Crypto Arbitrage))
    Lenguaje y runtime
      Java 21
      Eclipse Temurin JDK/JRE
      Project Reactor
    Spring ecosystem
      Spring Boot 3.5.14
      Spring WebFlux
      Spring Data Redis Reactive
      Spring Validation
      Spring Actuator
      WebClient
    Serialización y DX
      Jackson JSON
      Lombok
      Maven Wrapper
    Testing
      JUnit 5
      Spring Boot Test
      reactor-test
    Mensajería
      Redis 7.2-alpine
      Redis Pub/Sub
      5 topics de dominio
    Bases de datos
      PostgreSQL 15-alpine
      Evolution schema
    WhatsApp
      Evolution API
      WhatsApp Baileys
      Webhooks MESSAGES_UPSERT
    Exchanges WebSocket
      Binance bookTicker
      Kraken ticker v2
      Coinbase Advanced Trade
    Contenedores
      Docker
      Docker Compose v2
      Multi-stage Dockerfile
      Red crypto-arbitrage-net
      Volúmenes persistentes
    Build
      Apache Maven
      mvnw clean package
    Configuración
      application.yml
      Variables de entorno .env
      Bash scripts
    Protocolos
      WSS WebSocket
      HTTP REST
      Redis Pub/Sub
      WhatsApp messaging
```

### 8.3 Matriz tecnología → uso

| Tecnología | Versión / imagen | Dónde se usa |
|---|---|---|
| **Java** | 21 | Runtime de los 6 microservicios |
| **Spring Boot** | 3.5.14 | Framework base de todos los servicios |
| **Spring WebFlux** | 3.5.x | APIs REST reactivas |
| **Project Reactor** | 3.7.x | Programación reactiva (`Mono`, `Flux`) |
| **Spring Data Redis Reactive** | 3.5.x | Pub/Sub entre microservicios |
| **Spring Actuator** | 3.5.x | `/actuator/health`, métricas |
| **Spring Validation** | 3.5.x | Validación de DTOs REST |
| **WebClient** | WebFlux | Cliente Evolution API (whatsapp-approval) |
| **Jackson** | 2.x | JSON en Redis, REST y webhooks |
| **Lombok** | — | `@Getter`, `@Builder`, `@RequiredArgsConstructor` |
| **JUnit 5 + reactor-test** | — | Tests de contexto y reactivos |
| **Apache Maven** | Wrapper `mvnw` | Build de cada microservicio |
| **Redis** | 7.2-alpine | Bus de eventos + cache Evolution (DB 1) |
| **PostgreSQL** | 15-alpine | Persistencia Evolution API |
| **Evolution API** | evoapicloud/evolution-api:latest | Gateway WhatsApp |
| **WhatsApp Baileys** | vía Evolution | Conexión QR, envío/recepción mensajes |
| **Docker** | multi-stage | Empaquetado JAR → imagen JRE |
| **Eclipse Temurin** | 21-jdk / 21-jre alpine | Build y runtime en contenedor |
| **Docker Compose** | v2 | Orquestación local (9 servicios) |
| **Binance WS** | bookTicker | market-data-binance-service |
| **Kraken WS** | v2 ticker | market-data-kraken-service |
| **Coinbase WS** | Advanced Trade | market-data-coinbase-service |
| **Bash + curl + jq** | scripts/ | Setup Evolution y health checks |

### 8.4 Tecnologías por microservicio

```mermaid
flowchart LR
    subgraph Common["Stack común"]
        C["Java 21 · Spring Boot 3.5.14<br/>WebFlux · Redis Reactive<br/>Reactor · Jackson · Lombok"]
    end

    MDB["market-data-binance<br/>+ Binance WSS"]
    MDK["market-data-kraken<br/>+ Kraken WSS v2"]
    MDC["market-data-coinbase<br/>+ Coinbase WSS<br/>+ Actuator"]
    AE["arbitrage-engine<br/>+ deduplicación<br/>+ fee calculator"]
    WA["whatsapp-approval<br/>+ WebClient<br/>+ Evolution API<br/>+ Actuator"]
    ES["execution-simulator<br/>+ wallets in-memory<br/>+ PnL · dashboard"]

    Common --> MDB & MDK & MDC & AE & WA & ES
```

---

## Leyenda

| Símbolo | Significado |
|---|---|
| Línea sólida → | Flujo de datos / dependencia |
| Línea punteada -.-> | REST hacia UI / consulta |
| 🐳 Docker | Contenedor en `crypto-arbitrage-net` |
| PUBLISH / SUBSCRIBE | Redis Pub/Sub (fire-and-forget) |
| WSS | WebSocket externo hacia exchanges |
