# Pruebas de carga de Globalest (k6)

Suite reproducible con [Grafana k6](https://k6.io/) para saber cuánto aguanta una instancia de Globalest: peticiones por segundo, latencia (`p95`/`p99`), errores y qué recurso se agota primero.

## Preparación

1. **k6:** `winget install GrafanaLabs.k6` en Windows, `brew install k6` en macOS.
2. **Infraestructura y datos de ejemplo:**

   ```powershell
   .\dev.cmd infra
   .\dev.cmd seed
   ```

   No uses `.\dev.cmd all`: abre un backend con el limitador activo que ocupa el puerto 8080.
3. **Backend para medir**, sin limitador, con el compilador completo y sin reinicios automáticos:

   ```powershell
   cd backend
   .\mvnw.cmd spring-boot:run "-Dspring-boot.run.optimizedLaunch=false" "-Dspring-boot.run.jvmArguments=-Dspring.devtools.restart.enabled=false" "-Dspring-boot.run.arguments=--globalest.security.rate-limit.enabled=false"
   ```

   - `rate-limit.enabled=false`: por defecto, `RateLimitFilter` deja pasar 20 búsquedas de lugares y 10 inicios de sesión por minuto e IP. **Nunca lo desactives en producción.**
   - `optimizedLaunch=false`: `spring-boot:run` recorta el compilador JIT para arrancar antes, y así el backend rinde menos de lo que puede.
   - `devtools.restart.enabled=false`: si alguien compila durante la prueba, `devtools` reinicia el backend, y eso parece un fallo por carga.

## Scripts

| Script | Para qué sirve | Carga por defecto |
| --- | --- | --- |
| `smoke.js` | Comprobar que todo responde antes de medir. Incluye `/bbox` y `/nearby`, que la app no usa hoy | 5 usuarios, 30 s |
| `load.js` | Tráfico parecido al de la app | Rampa hasta 100 usuarios, 3 min |
| `stress.js` | Encontrar el límite del mapa (`/tours/map`) | 50 → 200 → 500 → 1000 usuarios, 5 min |

`load.js` reparte así las peticiones:

| Llamada | Peso |
| --- | --- |
| Mapa (`/tours/map`) | 55 % |
| Mapa con texto (`/tours/map?q=`) | 10 % |
| Ficha, horarios y reseñas de un tour | 10 % cada una |
| Buscar un lugar (`/places`) | 5 % (3 % si se prueba el login) |
| Login, solo con `TEST_EMAIL` y `TEST_PASSWORD` | 2 % |

Los pesos son una estimación: todavía no hay tráfico real del que sacarlos.

## Ejecución

Desde la raíz del proyecto. Empieza siempre por `smoke.js`: recién arrancado, Java va más lento y las primeras cifras no valen.

```powershell
k6 run infra/load-tests/smoke.js
k6 run infra/load-tests/load.js
k6 run infra/load-tests/stress.js

# 10.000 peticiones con 100 usuarios
k6 run --vus 100 --iterations 10000 infra/load-tests/load.js
```

Variables opcionales:

| Variable | Script | Uso |
| --- | --- | --- |
| `BASE_URL` | todos | Otro servidor. Por defecto, `http://localhost:8080` |
| `TEST_TOUR_ID` | `load.js` | Tour que se abre. Por defecto, el primero del mapa de Madrid |
| `TEST_EMAIL`, `TEST_PASSWORD` | `load.js` | Activan el login. Usa una cuenta de prueba |
| `TARGET_PATH` | `stress.js` | Medir otra ruta con la misma carga |

```powershell
$env:TARGET_PATH = "/api/v1/tours/bbox?minLat=40.35&minLon=-3.78&maxLat=40.48&maxLon=-3.62&limit=30"
k6 run infra/load-tests/stress.js
Remove-Item Env:TARGET_PATH
```

## Qué mirar en Grafana

Abre `http://127.0.0.1:3001` (panel `globalest-overview.json`) mientras corre k6:

1. **Latencia `p95` / `p99`:** en qué número de usuarios pasa de 300 ms.
2. **Errores 5xx:** deben quedarse por debajo del 1 %.
3. **CPU:** si ronda el 90 %, el límite es la máquina.
4. **HikariCP `active` / `pending`:** una cola en `pending` no significa por sí sola que falten conexiones. Con la CPU agotada, cada consulta tarda más y la cola aparece igual. Compruébalo repitiendo la prueba con otro `DB_POOL_MAX_SIZE`.
5. **Memoria JVM y Redis**, para detectar fugas.

## Medición de referencia

2026-12-27, portátil con Intel Core Ultra 7 155H y 32 GB, 68 tours en la base de datos (10 en la zona medida). `stress.js` sobre `/tours/map`, 228.819 peticiones y ningún error:

| Usuarios | Peticiones/s | p95 | CPU del equipo |
| --- | --- | --- | --- |
| ~200 | 392 | 5 ms | 35 % |
| ~500 | 1.009 | 8 ms | 50-70 % |
| ~1.000 | 1.993 | 44 ms | 85 % |

Con 1.000 usuarios la CPU está cerca del límite y el pool llega a llenarse por momentos (30 de 30). El punto de ruptura queda más arriba y no se ha medido.

`/tours/bbox` es mucho más pesada: devuelve los tours enteros. Se estabilizó en unas 750 peticiones/s, y su p95 pasó de 300 ms con unos 450 usuarios. Subir el pool de 30 a 60 no la mejoró.

## Límites de medir en un portátil

- k6, Docker y Java comparten la CPU. Las cifras sirven para comparar cambios, no para prometer un rendimiento en producción.
- Con pocos tours, los índices de PostGIS casi no trabajan. El seed deja unas decenas.
- Sube la carga poco a poco. Con 600 usuarios de golpe (`--vus 600`), Windows rechazó cientos de conexiones en el primer segundo.
- Para simular 10.000 usuarios simultáneos, reparte k6 entre varias máquinas contra un entorno de pruebas parecido a producción: un solo equipo se queda antes sin puertos.
