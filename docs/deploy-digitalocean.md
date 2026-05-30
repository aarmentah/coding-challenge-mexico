# Deploy en DigitalOcean

Guía paso a paso para levantar el stack completo (backend + dashboard Flutter) en un Droplet Ubuntu.

## Requisitos del Droplet

| Recurso | Recomendado |
|---------|-------------|
| Plan | **4 vCPU · 8 GB RAM · 160 GB SSD** (~$48/mo) |
| OS | **Ubuntu 22.04 LTS** |
| Región | La más cercana a ti |

Alternativa económica: **2 vCPU · 4 GB** si compilas imágenes Docker en tu Mac y solo haces `pull` en el servidor.

---

## Fase 1 — Crear y acceder al Droplet

1. En DigitalOcean: **Create Droplet**
2. Elige Ubuntu 22.04, plan 8 GB, añade tu **SSH key**
3. Anota la **IP pública** (ej. `164.92.xxx.xxx`)

```bash
ssh root@TU_IP
```

---

## Fase 2 — Bootstrap del servidor

Desde tu Mac (copia el script al servidor) o clona el repo directamente en el Droplet:

```bash
# En el Droplet
apt update && apt upgrade -y
apt install -y git curl ca-certificates ufw

# Instalar Docker (official)
curl -fsSL https://get.docker.com | sh
systemctl enable docker
systemctl start docker

# Usuario opcional (recomendado)
adduser deploy
usermod -aG docker deploy
```

O usa el script del repo:

```bash
git clone https://github.com/TU_USUARIO/coding-challenge-mexico.git
cd coding-challenge-mexico
chmod +x scripts/bootstrap-do.sh
./scripts/bootstrap-do.sh
```

---

## Fase 3 — Configurar variables de entorno

```bash
cd coding-challenge-mexico
cp .env.example .env
nano .env
```

```env
EVOLUTION_API_KEY=genera-una-clave-larga-y-segura
APPROVAL_AUTHORIZED_PHONE=5215512345678
SIMULATION_APPROVAL_REQUIRED=true

# URL pública del servidor (IP o dominio, sin barra final)
PUBLIC_URL=http://TU_IP
```

> **Importante:** `PUBLIC_URL` se usa en Evolution API. Si luego agregas dominio con HTTPS, cámbialo a `https://tudominio.com`.

---

## Fase 4 — Levantar el backend

### Opción A — Build en el servidor (8 GB RAM)

```bash
docker compose -f docker-compose.yml -f docker-compose.prod.yml up --build -d
```

El primer build tarda **5–10 minutos**.

### Opción B — Build local + deploy (4 GB RAM)

En tu Mac:

```bash
docker compose build
# Tag y push a DigitalOcean Container Registry (opcional)
```

En el Droplet, solo imágenes pre-built o `git pull` + build por servicio.

### Verificar

```bash
docker compose ps
./scripts/health-check.sh
```

Todos deben responder **OK**.

---

## Fase 5 — Firewall (UFW)

```bash
ufw allow OpenSSH
ufw allow 80/tcp
ufw allow 443/tcp

# Fase simple (API expuesta por IP): abre los puertos del stack
ufw allow 8080:8086/tcp

ufw enable
ufw status
```

Con **Nginx** (Fase 7), puedes cerrar 8081–8086 al público y dejar solo 80/443.

---

## Fase 6 — WhatsApp (Evolution API)

Evolution **no** se enrola solo. Tras el primer `up`:

```bash
# En el Droplet (con .env cargado)
export $(grep -v '^#' .env | xargs)
./scripts/setup-evolution.sh
```

Para ver el QR desde tu Mac (si 8080 no es público):

```bash
ssh -L 8080:localhost:8080 root@TU_IP
# En otra terminal local:
./scripts/show-whatsapp-qr.sh
```

Verifica conexión:

```bash
curl "http://localhost:8080/instance/connectionState/crypto-arbitrage" \
  -H "apikey: ${EVOLUTION_API_KEY}"
# Esperado: "state": "open"
```

---

## Fase 7 — Dashboard Flutter Web

### Build en tu Mac apuntando al Droplet

Reemplaza `TU_IP` por la IP pública:

```bash
cd arbitrage-platform-web

flutter pub get
flutter build web --release \
  --dart-define=API_HOST=http://TU_IP
```

Esto configura automáticamente los puertos 8081–8086.

### Subir al Droplet

```bash
rsync -avz build/web/ root@TU_IP:/var/www/crypto-arbitrage/
```

### Servir con Nginx (mismo origen = sin CORS)

En el Droplet:

```bash
apt install -y nginx
cp deploy/nginx/crypto-arbitrage.conf /etc/nginx/sites-available/crypto-arbitrage
sed -i "s/TU_DOMINIO_O_IP/TU_IP/g" /etc/nginx/sites-available/crypto-arbitrage
ln -sf /etc/nginx/sites-available/crypto-arbitrage /etc/nginx/sites-enabled/
rm -f /etc/nginx/sites-enabled/default
nginx -t && systemctl reload nginx
```

Build Flutter **sin** host (URLs relativas, mismo dominio):

```bash
flutter build web --release
rsync -avz build/web/ root@TU_IP:/var/www/crypto-arbitrage/
```

Abre en el navegador: `http://TU_IP`

---

## Fase 8 — HTTPS con dominio (opcional)

1. Apunta un registro **A** de tu dominio a la IP del Droplet
2. Actualiza `.env`: `PUBLIC_URL=https://tudominio.com`
3. Reinicia Evolution: `docker compose up -d evolution-api`
4. Instala Certbot:

```bash
apt install -y certbot python3-certbot-nginx
certbot --nginx -d tudominio.com
```

5. Rebuild Flutter con `API_HOST=https://tudominio.com` o sirve estático detrás del mismo Nginx (relativo).

---

## Fase 9 — Sembrar datos de demo

```bash
./scripts/seed-demo-data.sh --reset
```

---

## Arquitectura en producción

```
Internet
   │
   ▼
[Nginx :80/443] ──► /var/www/crypto-arbitrage  (Flutter)
   │
   ├── /simulation/  ──► 127.0.0.1:8084
   ├── /approval/    ──► 127.0.0.1:8086
   ├── /arbitrage/   ──► 127.0.0.1:8083
   └── /evolution/   ──► 127.0.0.1:8080  (opcional, admin)

Docker network (interno)
   redis · postgres · 6 microservicios · evolution-api
```

---

## Comandos útiles en producción

```bash
# Logs
docker compose logs -f execution-simulator-service

# Reiniciar un servicio
docker compose restart whatsapp-approval-service

# Actualizar código
git pull
docker compose -f docker-compose.yml -f docker-compose.prod.yml up --build -d

# Backup sesión WhatsApp
docker run --rm -v crypto-arbitrage_evolution_instances:/data -v $(pwd):/backup \
  alpine tar czf /backup/evolution-instances-backup.tar.gz -C /data .

# Monitoreo recursos
docker stats
free -h
df -h
```

---

## Troubleshooting

| Problema | Solución |
|----------|----------|
| Build OOM (exit 137) | Usa droplet 8 GB o build local; añade swap `fallocate -l 4G /swapfile` |
| Dashboard "Backend offline" | Verifica firewall, `health-check.sh`, CORS o usa Nginx mismo origen |
| WhatsApp no envía | `connectionState` debe ser `open`; revisa `EVOLUTION_API_KEY` |
| CORS en Flutter | Prefiere Nginx (misma URL) o añade tu dominio en `CorsConfig` |
| Puertos ocupados | `ss -tlnp \| grep 8080` |
| Contenedor reinicia | `docker compose logs NOMBRE` |

---

## Checklist final

- [ ] Droplet 8 GB creado con SSH key
- [ ] Docker instalado
- [ ] `.env` configurado (`EVOLUTION_API_KEY`, `APPROVAL_AUTHORIZED_PHONE`, `PUBLIC_URL`)
- [ ] `docker compose up -d` OK
- [ ] `./scripts/health-check.sh` pasa
- [ ] WhatsApp enrolado (`state: open`)
- [ ] Flutter build + Nginx (o puertos abiertos)
- [ ] `./scripts/seed-demo-data.sh --reset` para demo
- [ ] Firewall configurado

---

## Referencias

- [docker-compose.md](./docker-compose.md)
- [evolution-api-whatsapp.md](./evolution-api-whatsapp.md)
- [variables-de-entorno.md](./variables-de-entorno.md)
