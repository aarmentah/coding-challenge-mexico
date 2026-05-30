# Evolution API y WhatsApp — Guía completa

Esta guía cubre la integración entre **Evolution API**, **whatsapp-approval-service** y el flujo de aprobación humana antes de simular trades.

## Conceptos clave: dos teléfonos distintos

| Rol | Qué es | Dónde se configura |
|---|---|---|
| **Bot WhatsApp** | Cuenta conectada vía QR que envía/recibe mensajes | Evolution API (`instance/create` + `instance/connect`) |
| **Operador autorizado** | Persona que recibe alertas y responde SI/NO | `.env` → `APPROVAL_AUTHORIZED_PHONE` |

Pueden ser el **mismo** número (pruebas) o **distintos** (bot dedicado → operador humano).

Evolution API **no** tiene endpoint para definir el destinatario de alertas. Eso lo controla `whatsapp-approval-service` al llamar:

```
POST http://evolution-api:8080/message/sendText/crypto-arbitrage
Body: { "number": "<APPROVAL_AUTHORIZED_PHONE>", "text": "..." }
```

---

## Prerrequisitos

1. Stack levantado: `docker compose up --build`
2. Archivo `.env` con `EVOLUTION_API_KEY` y `APPROVAL_AUTHORIZED_PHONE`
3. La misma `EVOLUTION_API_KEY` en Evolution (`AUTHENTICATION_API_KEY`) y en `whatsapp-approval-service`

---

## Setup automatizado

```bash
# Carga variables desde .env
source .env 2>/dev/null || export $(grep -v '^#' .env | xargs)

./scripts/setup-evolution.sh
```

El script ejecuta: crear instancia → mostrar QR → configurar webhook → verificar estado.

---

## Setup manual paso a paso

### 1. Crear instancia WhatsApp

```bash
export EVOLUTION_API_KEY="tu-clave"   # misma que en .env

curl -X POST "http://localhost:8080/instance/create" \
  -H "Content-Type: application/json" \
  -H "apikey: ${EVOLUTION_API_KEY}" \
  -d '{
    "instanceName": "crypto-arbitrage",
    "integration": "WHATSAPP-BAILEYS",
    "qrcode": true
  }'
```

| Campo | Valor | Notas |
|---|---|---|
| `instanceName` | `crypto-arbitrage` | Debe coincidir con `EVOLUTION_INSTANCE_NAME` |
| `integration` | `WHATSAPP-BAILEYS` | Conexión vía QR (WhatsApp Web) |
| `qrcode` | `true` | Genera QR en la respuesta |

### 2. Enrolar celular (escanear QR)

```bash
curl "http://localhost:8080/instance/connect/crypto-arbitrage" \
  -H "apikey: ${EVOLUTION_API_KEY}"
```

1. Abre WhatsApp en el celular del **bot**
2. Ve a **Dispositivos vinculados** → **Vincular dispositivo**
3. Escanea el QR de la respuesta (campo `base64` o abre en navegador según versión Evolution)

Verificar conexión:

```bash
curl "http://localhost:8080/instance/connectionState/crypto-arbitrage" \
  -H "apikey: ${EVOLUTION_API_KEY}"
```

Estado esperado: `"state": "open"` (conectado).

### 3. Configurar destinatario de mensajes

**No es un endpoint de Evolution.** Edita `.env` en la raíz del repo:

```env
APPROVAL_AUTHORIZED_PHONE=5215512345678
```

Formato: **E.164 sin signo `+`**

| País | Ejemplo |
|---|---|
| México | `521` + 10 dígitos → `5215512345678` |
| Argentina | `549` + número |
| España | `34` + número |

Reinicia el servicio para aplicar cambios:

```bash
docker compose up -d whatsapp-approval-service
```

### 4. Configurar webhook (respuestas entrantes)

Evolution debe notificar a `whatsapp-approval-service` cuando llega un mensaje:

```bash
curl -X POST "http://localhost:8080/webhook/set/crypto-arbitrage" \
  -H "Content-Type: application/json" \
  -H "apikey: ${EVOLUTION_API_KEY}" \
  -d '{
    "webhook": {
      "enabled": true,
      "url": "http://whatsapp-approval-service:8086/webhook/evolution",
      "webhookByEvents": false,
      "events": ["MESSAGES_UPSERT"]
    }
  }'
```

| Campo | Valor | Por qué |
|---|---|---|
| `url` | `http://whatsapp-approval-service:8086/webhook/evolution` | DNS interno Docker; Evolution llama desde su contenedor |
| `events` | `["MESSAGES_UPSERT"]` | Mensajes entrantes (respuestas del operador) |
| `webhookByEvents` | `false` | Una sola URL para todos los eventos |

Verificar webhook configurado:

```bash
curl "http://localhost:8080/webhook/find/crypto-arbitrage" \
  -H "apikey: ${EVOLUTION_API_KEY}"
```

**Receptor en el microservicio:**

```
POST http://localhost:8086/webhook/evolution   (desde fuera de Docker)
POST http://whatsapp-approval-service:8086/webhook/evolution   (desde Evolution)
```

---

## Flujo de aprobación end-to-end

```mermaid
sequenceDiagram
    participant AE as arbitrage-engine
    participant R as Redis
    participant WA as whatsapp-approval
    participant EVO as Evolution API
    participant OP as Operador WhatsApp
    participant ES as execution-simulator

    AE->>R: PUBLISH arbitrage.opportunity
    R->>WA: SUBSCRIBE arbitrage.opportunity
    WA->>EVO: POST /message/sendText/crypto-arbitrage
    EVO->>OP: WhatsApp "Responde SI {id} / NO {id}"
    OP->>EVO: Mensaje "SI abc-123"
    EVO->>WA: POST /webhook/evolution (MESSAGES_UPSERT)
    WA->>WA: Valida teléfono autorizado
    WA->>R: PUBLISH trade.approved
    R->>ES: SUBSCRIBE trade.approved
    ES->>ES: Simula trade
    ES->>R: PUBLISH trade.simulated
```

### Formato del mensaje enviado

El operador recibe un texto como:

```
🚨 Oportunidad de Arbitraje BTC

ID: abc-123-def

Comprar: BINANCE BTCUSDT
Precio compra: $73500
...

Responde:
SI abc-123-def
NO abc-123-def

Expira en 5 minutos.
```

### Respuestas válidas

| Respuesta | Acción | Topic Redis |
|---|---|---|
| `SI {opportunityId}` | Aprueba | `trade.approved` |
| `SÍ {opportunityId}` | Aprueba | `trade.approved` |
| `YES {opportunityId}` | Aprueba | `trade.approved` |
| `NO {opportunityId}` | Rechaza | `trade.rejected` |
| `REJECT {opportunityId}` | Rechaza | `trade.rejected` |

El `{opportunityId}` debe coincidir exactamente con el ID del mensaje.

### Expiración

Las solicitudes expiran en **5 minutos** (`approval.expiration-minutes`). Si no hay respuesta, se publica `trade.rejected` con razón `EXPIRED`.

---

## Endpoints Evolution API (referencia)

| Método | Ruta | Uso |
|---|---|---|
| POST | `/instance/create` | Crear instancia |
| GET | `/instance/connect/{name}` | Obtener QR |
| GET | `/instance/connectionState/{name}` | Estado de conexión |
| GET | `/instance/fetchInstances` | Listar instancias |
| DELETE | `/instance/delete/{name}` | Eliminar instancia |
| POST | `/message/sendText/{name}` | Enviar mensaje (usado internamente por el microservicio) |
| POST | `/webhook/set/{name}` | Configurar webhook |
| GET | `/webhook/find/{name}` | Consultar webhook |

Todas las peticiones requieren header: `apikey: <EVOLUTION_API_KEY>`

Documentación oficial: [Evolution API — Docker](https://doc.evolution-api.com/)

---

## Endpoints whatsapp-approval-service

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/approval/health` | Estado, contadores y topics |
| GET | `/approval/pending` | Solicitudes pendientes |
| GET | `/approval/audit` | Historial completo |
| GET | `/approval/audit/{opportunityId}` | Detalle por oportunidad |
| POST | `/approval/manual/{opportunityId}/approve` | Aprobar sin WhatsApp |
| POST | `/approval/manual/{opportunityId}/reject` | Rechazar sin WhatsApp |
| POST | `/approval/clear` | Limpiar cache en memoria |
| POST | `/webhook/evolution` | Webhook de Evolution (no llamar manualmente) |

### Health check

```bash
curl -s http://localhost:8086/approval/health | jq
```

Campos útiles:

| Campo | Significado |
|---|---|
| `pendingApprovals` | Esperando respuesta |
| `notified` | Mensajes WhatsApp enviados |
| `approved` / `rejected` | Decisiones procesadas |
| `lastOpportunityReceivedAt` | Última oportunidad de Redis |
| `lastWebhookReceivedAt` | Último webhook de Evolution |

---

## Modo sin aprobación WhatsApp

Para desarrollo o demos sin WhatsApp, en `.env`:

```env
SIMULATION_APPROVAL_REQUIRED=false
```

Reinicia el simulador:

```bash
docker compose up -d execution-simulator-service
```

Con `false`, `execution-simulator-service` consume `arbitrage.opportunity` directamente (sin pasar por WhatsApp).

---

## Persistencia

| Dato | Dónde persiste |
|---|---|
| Sesión WhatsApp (QR escaneado) | Volumen Docker `evolution_instances` |
| Instancias Evolution en DB | Volumen `evolution_postgres_data` |
| Solicitudes de aprobación | Memoria de `whatsapp-approval-service` (se pierde al reiniciar) |

---

## Troubleshooting WhatsApp

| Problema | Solución |
|---|---|
| **"No se puede vincular el dispositivo"** al escanear | **No escanees el QR ASCII de los logs Docker.** Usa `./scripts/show-whatsapp-qr.sh` → abre imagen PNG en el navegador |
| QR expirado | El QR dura ~60 s. Refresca con `./scripts/show-whatsapp-qr.sh` o botón en el HTML |
| Límite de dispositivos | WhatsApp permite máx. **4 dispositivos vinculados**. Ve a WhatsApp → Dispositivos vinculados → elimina uno viejo |
| Instancia en loop `connecting` | Borrar y recrear: `curl -X DELETE .../instance/delete/crypto-arbitrage` y volver a `./scripts/setup-evolution.sh` |
| Mismo celular bot y operador | Puedes usar el mismo número, pero el QR se escanea con **ese** WhatsApp |
| WhatsApp Business | Algunas cuentas Business fallan con Baileys; prueba con WhatsApp normal o actualiza versión en `docker-compose.yml` |
| QR no aparece | Revisar logs: `docker compose logs evolution-api`. Variables `CONFIG_SESSION_PHONE_VERSION` y `WEB_VERSION` en compose |
| Mensaje no llega al operador | Verificar `connectionState=open`; confirmar `APPROVAL_AUTHORIZED_PHONE` |
| Webhook `UNAUTHORIZED` | El número que responde ≠ `APPROVAL_AUTHORIZED_PHONE` |
| Webhook `NOT_FOUND` | ID en respuesta no coincide con oportunidad activa |
| Webhook `IGNORED` | Formato de respuesta incorrecto; usar `SI {id}` o `NO {id}` |
| Evolution no alcanza webhook | URL debe ser `http://whatsapp-approval-service:8086/...` (no `localhost`) |
| API key inválida | Misma clave en `.env`, Evolution y header `apikey` |
