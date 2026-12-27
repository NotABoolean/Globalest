# Pruebas de carga de Globalest (k6)

Esta carpeta contiene una suite reproducible con [Grafana k6](https://k6.io/) para medir el techo real de una instancia de Globalest (RPS sostenidos, latencia `p50/p95/p99`, errores y saturación del pool HikariCP / JVM).

## Requisitos

1. Infraestructura y backend en marcha (`.\dev.cmd all`).
2. `k6` instalado (`winget install GrafanaLabs.k6` en Windows, o `brew install k6` en macOS).
3. Base de datos poblada con un volumen realista de tours/paradas para que los índices GIST de PostGIS trabajen bajo condiciones cercanas a producción.

> **Importante sobre Rate Limiting:** por defecto `RateLimitFilter` limita `GET /api/v1/places` a 20 req/min y `POST /api/v1/auth/login` a 10 req/min por IP. Si quieres medir el **throughput puro** del backend en un entorno aislado de staging/local, desactívalo solo durante ese benchmark con `globalest.security.rate-limit.enabled=false` (nunca en producción).

## Scripts disponibles

| Script | Objetivo | Carga por defecto |
| --- | --- | --- |
| `smoke.js` | Verificar que los endpoints y thresholds responden bien | 5 VUs durante 30 s |
| `load.js` | Simular tráfico mixto realista (70% mapa, 20% búsqueda/detalle, 10% opcional login) | Rampa hasta 100 VUs (3 min) |
| `stress.js` | Encontrar el punto de ruptura de 1 instancia | Escalones 50 → 200 → 500 → 1000 VUs |

## Ejecución

```powershell
# Smoke test rápido
k6 run infra/load-tests/smoke.js

# Prueba de carga contra otro host o con un tour real y login opcional
$env:BASE_URL = "http://localhost:8080"
$env:TEST_TOUR_ID = "<uuid-de-un-tour-existente>"
$env:TEST_EMAIL = "usuario@ejemplo.com"
$env:TEST_PASSWORD = "tu-password"
k6 run infra/load-tests/load.js

# Prueba de estrés para encontrar el techo de la instancia
k6 run infra/load-tests/stress.js
```

## Qué observar en Grafana

Abre `http://127.0.0.1:3001` (dashboard `globalest-overview.json`) mientras corre k6 y vigila:

1. **Latencia HTTP `p95` / `p99`** (objetivo base: `p95 < 300 ms`).
2. **Tasa de errores 5xx** (objetivo: `< 1%` en `load.js`).
3. **HikariCP `active` / `pending` connections**: con Virtual Threads activos, el primer cuello de botella suele aparecer aquí cuando las consultas PostGIS tardan más de lo previsto.
4. **CPU y memoria JVM / GC** + uso de memoria en **Redis**.

> Para simular 10.000+ usuarios concurrentes reales, no lances todo desde un único portátil (los puertos efímeros se agotan alrededor de 30k–40k sockets): ejecuta k6 de forma distribuida contra un entorno staging equivalente a producción.
