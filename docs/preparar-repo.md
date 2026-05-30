# Antes de subir al repositorio

## Checklist

- [ ] Copiar `.env.example` → `.env` local (`.env` **no** se sube)
- [ ] No incluir `whatsapp-qr.html` (generado por `show-whatsapp-qr.sh`)
- [ ] No incluir `target/`, `build/`, `.dart_tool/`
- [ ] Revisar que no haya API keys ni teléfonos reales en archivos trackeados

## Limpiar artefactos de build

```bash
rm -rf */target arbitrage-platform-web/build arbitrage-platform-web/.dart_tool
```

## Primer commit sugerido

```bash
git add .
git status   # Verificar que .env NO aparece
git commit -m "Initial commit: microservices, Flutter dashboard, docs and scripts"
git push -u origin main
```

## Archivos ignorados (`.gitignore`)

| Patrón | Motivo |
|--------|--------|
| `.env` | Secretos |
| `whatsapp-qr.html` | QR temporal |
| `target/` | Build Maven (por servicio) |
| `build/`, `.dart_tool/` | Build Flutter |
