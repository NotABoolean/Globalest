# Guía de Despliegue Web — Globalest

Esta guía explica cómo publicar Globalest en un VPS Linux (recomendado: **Hetzner CX23 4 GB RAM ~€7,25/mes** o **CX33 8 GB ~€10,88/mes** IVA incluido) usando TLS automático con Caddy, Redis separado (`auth` vs `cache`), backend Java 25 y pre-render SEO para bots y previsualizaciones sociales.

---

## 1. Preparar el servidor (una sola vez)

1. Instala Docker y el plugin `docker compose`.
2. Añade **4 GB de swap** si usas un VPS de 4 GB (`fallocate -l 4G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile`).
3. Abre en el firewall únicamente los puertos `22` (SSH), `80` (HTTP) y `443` (HTTPS/HTTP3). **No expongas** `5432`, `6379`, `8080`, `9090` ni `3001`.
4. Apunta el registro DNS `A`/`AAAA` de tu dominio (`globalest.tu-dominio.com`) a la IP del VPS.

---

## 2. Configurar variables de entorno

```bash
cp .env.prod.example .env.prod
chmod 600 .env.prod
```

Rellena contraseñas largas y aleatorias (`openssl rand -base64 32` para contraseñas y `openssl rand -base64 48` para `JWT_SECRET`).

> **Importante:** cambia `PLACES_USER_AGENT` a tu dominio y correo real para cumplir la política de Nominatim mientras no migres a Geoapify.

---

## 3. Arrancar en producción

```bash
docker compose --env-file .env.prod -f docker-compose.prod.yml up -d --build
docker compose --env-file .env.prod -f docker-compose.prod.yml ps
```

Qué levanta:
- **`caddy`:** compila `frontend/` con `expo export --platform web`, sirve la SPA estática con TLS automático, envía `/api/*`, `/robots.txt`, `/sitemap.xml` y `/share/*` al backend, y reescribe `/tour/*` hacia `/share/tour/*` para bots (WhatsApp, X, Telegram, LinkedIn, Googlebot).
- **`backend`:** Spring Boot 4.1.4 (Java 25) con `-Xmx1152m`, `FORWARD_HEADERS_STRATEGY=native`, `MEDIA_MAX_CONCURRENT_SANITIZATIONS=2`, URL pública fija de medios y Swagger desactivado.
- **`postgres`:** PostGIS 15-3.3 con tuning para 4 GB y Flyway aplicando las migraciones automáticamente.
- **`redis-auth`:** `noeviction` + AOF (refresh tokens, lápidas anti-robo, *rate limits* y turnos Nominatim).
- **`redis-cache`:** `allkeys-lru` (caché de lugares e historial de tours).
- **`prometheus` + `grafana` + `redis-exporter`:** escuchando solo en `127.0.0.1`. Para abrir Grafana desde tu portátil:
  ```bash
  ssh -L 3001:127.0.0.1:3001 usuario@tu-vps
  ```

---

## 4. Copias de seguridad y actualización

- **Copia diaria de la base de datos y de las fotos** (cron). Deja dos archivos por día en `backups/` y borra los de más de 14 días:
  ```bash
  0 3 * * * cd /opt/globalest && ENV_FILE=.env.prod sh scripts/backup-db.sh >> /var/log/globalest-backup.log 2>&1
  ```
- **Guárdala también fuera del servidor.** Si se pierde el VPS, se pierden las copias que estén en él. Con `rclone` configurado, añade `R2_REMOTE=r2:globalest-backups` delante de `sh` y se suben solas. En R2 no se borran las antiguas: ponle una regla de caducidad.
- **Probar restauración** al menos una vez, con la base y las fotos de la misma fecha:
  ```bash
  docker compose --env-file .env.prod -f docker-compose.prod.yml exec -T postgres pg_restore -U globalest -d globalest --clean --if-exists < backups/globalest-FECHA.dump
  docker compose --env-file .env.prod -f docker-compose.prod.yml exec -T backend sh -c 'cd "$MEDIA_UPLOAD_DIR" && tar -xf -' < backups/globalest-fotos-FECHA.tar
  ```
- **Límite conocido:** cada día se copian todas las fotos. Cuando ocupen varios GB, convendrá pasarlas a R2 o copiar solo las nuevas.
- **Alternativa híbrida:** si prefieres sacar el frontend y las imágenes del VPS, despliega `frontend/dist` en **Cloudflare Pages (\$0)** y crea un adaptador `S3MediaStorageAdapter` sobre `MediaStoragePort` apuntando a **Cloudflare R2 (\$0 hasta 10 GB, \$0 egress)**.

---

## 5. Checklist antes de abrir al público real

- Sustituir `OSRM FOSSGIS` (`routing.openstreetmap.de`) y `Nominatim` público (p. ej. **Geoapify** free tier 3.000 req/día).
- Configurar emails transaccionales (verificación de correo, recuperación de contraseña) y política RGPD/cookies.

---

## 6. Despliegue híbrido con Cloudflare Pages + BD/Redis gestionados

Si prefieres publicar la web gratis en **Cloudflare Pages** (permite uso comercial en el plan Free) y conectar el backend Java 25 a servicios gestionados (Neon/Supabase + Upstash) o a un VPS aparte (Oracle Cloud Always Free ARM o Hetzner CX23):

### Configuración en Cloudflare Pages
- **Root directory:** `frontend`
- **Build command:** `npx expo export --platform web`
- **Build output directory:** `dist`
- **Ojo con las fuentes:** este comando deja las fuentes en `dist/assets/node_modules`, que Pages no sube. Antes de usar esta vía hay que cambiar el nombre de esa carpeta, como hace `frontend/scripts/publish-demo.js` con la demo.
- **Variables de entorno:**
  - `EXPO_PUBLIC_API_URL=https://api.tu-dominio.com`
  - `API_ORIGIN=https://api.tu-dominio.com`

El repositorio ya incluye:
- `frontend/functions/_middleware.js`: replica el pre-render `@seo_bots` de Caddy (`/tour/*` → `/share/tour/*` para WhatsApp, X, Telegram, LinkedIn, Googlebot) y reenvía `/robots.txt`, `/sitemap.xml` y `/share/*` al backend. Si el backend falla o devuelve `5xx` en una vista previa, cae automáticamente a la SPA.
- `frontend/public/_headers`: aplica cabeceras de seguridad en estáticos. No pone caché larga en `/_expo/static/*`: si falta un archivo, Pages responde con `index.html`, y el navegador lo guardaría como si fuera el código.

### Variables del backend para Neon/Supabase y Upstash
- **PostgreSQL + PostGIS (Neon o Supabase):**
  ```env
  POSTGRES_URL=jdbc:postgresql://HOST_PROVEEDOR:5432/NOMBRE_BD?sslmode=require
  POSTGRES_USER=usuario
  POSTGRES_PASSWORD=contrasena
  DB_POOL_MAX_SIZE=10
  ```
  *(Si `POSTGRES_URL` está vacío, Spring Boot usa `POSTGRES_HOST`, `POSTGRES_PORT` y `POSTGRES_DB` como en local y Docker Compose.)*
- **Redis con TLS (Upstash u otro proveedor gestionado):**
  ```env
  REDIS_HOST=tu-db.upstash.io
  REDIS_PORT=6379
  REDIS_USERNAME=default
  REDIS_PASSWORD=tu_token
  REDIS_SSL_ENABLED=true
  ```
  Si usas una segunda instancia para caché, añade también `REDIS_CACHE_HOST`, `REDIS_CACHE_PORT`, `REDIS_CACHE_USERNAME`, `REDIS_CACHE_PASSWORD` y `REDIS_CACHE_SSL_ENABLED=true`. Si `REDIS_CACHE_HOST` queda vacío, se reutiliza el Redis principal.

---

## 7. Publicar Demo interactiva a 0 € en Cloudflare Pages (`EXPO_PUBLIC_DEMO_MODE=true`)

Para enseñar Globalest a startups, empresas o clientes sin pagar servidor ni depender de *cold starts*, activa el modo demo estático:

```bash
cd frontend
npm run demo:publish
```

Compila, corrige las fuentes y sube el resultado a **https://globalest.pages.dev** (proyecto `globalest` de Cloudflare Pages). La primera vez en un equipo hay que iniciar sesión con `npx wrangler login`. Para compilar sin publicar: `npm run demo:build`, que deja la web en `frontend/dist`.

- **Se publica lo que hay en tu carpeta**, también los cambios sin commit. La web no se actualiza sola al subir a GitHub.
- **Por qué un script y no `expo export` a secas:** Pages no sube carpetas llamadas `node_modules` y Expo deja ahí las fuentes. El script cambia el nombre de esa carpeta; sin eso, la web sale sin tipografía ni iconos.
- **Volver atrás:** en el panel de Cloudflare, *Workers & Pages → globalest → Deployments*, se puede recuperar una versión anterior.

En este modo no se necesita `EXPO_PUBLIC_API_URL` ni backend activo: se cargan 22 tours repartidos por el mundo, nueve de ellos en Barcelona, con fechas futuras dinámicas, sesión de ejemplo ya iniciada y persistencia en `localStorage` para probar reservas, cancelaciones, reseñas y publicación de tours, más un aviso discreto con botón **Reiniciar**. El backend Java 25 + PostGIS + Redis permanece intacto en `backend/`.
