# Arquitectura y Flujos de Globalest

> **Idea propia en una frase:** *Descubrir y reservar tours locales sobre un globo que se convierte en mapa de calles.*
>
> **Fecha de verificación:** 26 de diciembre de 2026 (sobre el código real, incluidos los cambios sin commit de «Del globo al mapa»).

---

## 1. Lo que promete el README frente a lo que hace el código hoy

Los README cuentan intenciones; el código dice la verdad. Antes de tocar nada, aquí tienes la foto exacta:

| Área | Promesa en `README.md` / `AGENTS.md` | Estado real en código | Dónde mirar |
| --- | --- | --- | --- |
| Backend base | Java 25 + Spring Boot 4.1.4 | **Hecho y verificado** | [`backend/pom.xml`](../backend/pom.xml) |
| Arquitectura Hexagonal | Pureza en `domain`, puertos y adaptadores | **Hecho** (`domain` 100 % Java puro; una fuga menor en `application`: `AccessDeniedException`) | [`HexagonalArchitectureTest.java`](../backend/src/test/java/com/sebas/globalest/HexagonalArchitectureTest.java) |
| Usuarios y autenticación | Roles `TRAVELER`/`COMPANY`, JWT | **Hecho y endurecido** (Argon2id + `dummyHash`, cookie `HttpOnly` web, `SecureStore` móvil, familias anti-robo) | `backend/src/main/java/com/sebas/globalest/user/` |
| Tours y PostGIS | Experiencias geolocalizadas, consultas espaciales | **Hecho** (radio, bbox, pines ligeros `/map`, hasta 20 paradas, fotos saneadas CDR `mini`/`media`) | `backend/src/main/java/com/sebas/globalest/tour/` |
| Reservas | Módulo `booking` | **Hecho** (por salida concreta con zona horaria `Timeshape`, `FOR UPDATE OF o`, `Idempotency-Key`, cancelación 24 h antes; el autor, 7 días antes o por causa mayor) | `backend/src/main/java/com/sebas/globalest/booking/` |
| Reseñas | `review/` en `README.md` | **Hecho** (nota 1–5, única por usuario/tour, auto-reseña bloqueada) | `backend/src/main/java/com/sebas/globalest/review/` |
| Búsqueda de lugares | `place/` en `README.md` | **Hecho** (proxy backend hacia Nominatim con caché 30 d y turno 1,1 s en Redis) | `backend/src/main/java/com/sebas/globalest/place/` |
| Frontend móvil y web | React Native + RN Web | **Hecho** (Expo 58, RN 0.88.2, Expo Router, MapLibre GL JS en `iframe`/`WebView`, modo oscuro inicial) | `frontend/src/` |
| Observabilidad | Prometheus y Grafana en `README.md` | **Hecho** (Actuator + Prometheus + `redis-exporter` + Grafana en `127.0.0.1`) | [`docker-compose.yml`](../docker-compose.yml) |
| Chat / WebSockets STOMP | WebSockets en `AGENTS.md`; `README.md` dice que falta | **No existe todavía** (ni paquete ni dependencia en `pom.xml`) | Pendiente futuro |
| Red social / feed de amigos | `AGENTS.md`; `README.md` dice que falta | **No existe todavía** (solo historial privado de tours vistos en Redis) | Pendiente futuro |

---

## 2. Mapa general del sistema

```mermaid
flowchart TB
    subgraph Clientes["Clientes (Expo 58 / React Native 0.88.2)"]
        WEB["Navegador Web (RN Web SPA)"]
        IOS["iPhone (iOS)"]
        AND["Android"]
    end

    subgraph MapaAislado["Mapa aislado dentro de cada cliente"]
        ML["MapLibre GL JS 5.24.2 (iframe sandbox o WebView)"]
        SKY["skyScript.ts (cielo con constelaciones reales)"]
    end

    subgraph Terceros["Servicios externos (hoy publicos / demo)"]
        UNPKG["unpkg.com (JS y CSS MapLibre con SRI)"]
        OFM["OpenFreeMap (teselas vectoriales y fuentes)"]
        OSRM["OSRM FOSSGIS (rutas a pie, 1 req/s solo demo)"]
        NOM["Nominatim OSM (busqueda de lugares, 1 req/s)"]
    end

    subgraph Backend["Backend Spring Boot 4.1.4 (Java 25 + Virtual Threads)"]
        SEC["SecurityConfig + RateLimitFilter"]
        API["Controladores REST (/api/v1/...)"]
        TS["Timeshape (mapa zonas horarias ~200 MB)"]
        CDR["ImageSanitizer (CDR + mini/media)"]
        DISK["Disco local (uploads/tour-images)"]
    end

    subgraph Datos["Infraestructura Docker (hoy en 127.0.0.1)"]
        PG["PostgreSQL 15 + PostGIS 3.3 (4 indices GiST)"]
        RD["Redis 7 (256 MB, allkeys-lru)"]
        EXP["redis-exporter (puerto interno 9121)"]
        PROM["Prometheus 3.2.1 (scrape 5s, 15d)"]
        GRAF["Grafana OSS 11.5.2 (127.0.0.1:3001)"]
    end

    WEB --> API
    IOS --> API
    AND --> API
    WEB --> ML
    IOS --> ML
    AND --> ML
    ML --> SKY
    ML --> UNPKG
    ML --> OFM
    Clientes --> OSRM

    API --> SEC
    API --> PG
    API --> RD
    API --> NOM
    API --> TS
    API --> CDR
    CDR --> DISK
    EXP --> RD
    PROM -->|"Bearer METRICS_SCRAPE_TOKEN"| API
    PROM --> EXP
    GRAF --> PROM
```

**Por qué está hecho así:** separa la experiencia visual (Expo + MapLibre aislado) de la lógica crítica (Spring Boot + PostGIS). Los clientes nunca hablan directo con Nominatim: el backend hace de escudo para proteger IPs y respetar `1 req/s`.

**Qué ganas y qué pagas:**
- *Ganas:* un solo backend tipado y seguro, una sola base geoespacial real (PostGIS) y un mapa que no puede robar cookies ni tokens porque vive aislado.
- *Pagas:* hoy el mapa depende de tres servicios externos gratuitos sin SLA (OpenFreeMap, OSRM demo y Nominatim público) y las fotos viven en disco local, lo que bloquea escalar a dos réplicas.

**Dónde mirar:** [`docker-compose.yml`](../docker-compose.yml), [`application.properties`](../backend/src/main/resources/application.properties), [`SecurityConfig.java`](../backend/src/main/java/com/sebas/globalest/shared/infrastructure/security/SecurityConfig.java).

---

## 3. Interior hexagonal del backend y fronteras entre módulos

```mermaid
flowchart LR
    subgraph Entrada["Adaptadores de entrada (in/web)"]
        CTRL["Controllers REST + DTOs (@Valid)"]
        EXC["ProblemDetailExceptionHandler (RFC 9457)"]
    end

    subgraph App["Capa de aplicacion (application/service)"]
        UC["Use Cases (Servicios @Transactional)"]
    end

    subgraph Dominio["Nucleo puro Java (domain)"]
        PIN["Puertos de entrada (port/in)"]
        MOD["Modelos, Value Objects y Reglas"]
        POUT["Puertos de salida (port/out)"]
    end

    subgraph Salida["Adaptadores de salida (infrastructure/adapter/out)"]
        JPA["Postgres / PostGIS Adapters"]
        RED["Redis Adapters (Refresh, History, Place, Turn)"]
        NOMAD["NominatimPlaceProvider"]
        TIME["TimeshapeTimeZoneResolver"]
        STORE["LocalDiskMediaStorageAdapter"]
    end

    CTRL --> PIN
    UC -.->|"implementa"| PIN
    UC --> MOD
    UC --> POUT
    JPA -.->|"implementa"| POUT
    RED -.->|"implementa"| POUT
    NOMAD -.->|"implementa"| POUT
    TIME -.->|"implementa"| POUT
    STORE -.->|"implementa"| POUT
    MOD -->|"excepciones"| EXC
```

**Atajos SQL reales entre módulos (invisibles para ArchUnit):**

```mermaid
flowchart LR
    booking["Modulo booking"] -- "SQL: tours y tour_occurrences (FOR UPDATE OF o)" --> tour["Modulo tour"]
    tour -- "SQL: bookings (plazas confirmadas)" --> booking
    tour -- "SQL: users (nombres de autor)" --> user["Modulo user"]
    review["Modulo review"] -- "SQL: tours (existe y author_id)" --> tour
    booking -. "Java: InvalidCredentialsException" .-> user
    review -. "Java: InvalidCredentialsException" .-> user
    tour -. "Java: InvalidCredentialsException" .-> user
```

**Por qué está hecho así:** en `domain/` no entra ni Spring ni JPA ni JTS. Si cambias Redis por Valkey o el disco local por Cloudflare R2, el negocio no se entera.

**Dónde flaquea hoy:** `ManageTourOccurrencesService` importa `AccessDeniedException` de Spring Security (`application/`). Además, los adaptadores cruzan tablas con SQL directo en **cuatro direcciones** (`booking <-> tour`, `tour -> user`, `review -> tour`). En `BookingPostgresAdapter` el `JOIN ... FOR UPDATE OF o` compensa por atomicidad ACID; en las otras tres lecturas simples conviene un puerto de lectura explícito.

**Dónde mirar:** [`HexagonalArchitectureTest.java`](../backend/src/test/java/com/sebas/globalest/HexagonalArchitectureTest.java), [`BookingPostgresAdapter.java`](../backend/src/main/java/com/sebas/globalest/booking/infrastructure/adapter/out/persistence/BookingPostgresAdapter.java), [`TourPostgresAdapter.java`](../backend/src/main/java/com/sebas/globalest/tour/infrastructure/adapter/out/persistence/TourPostgresAdapter.java).

---

## 4. Arquitectura del frontend y puente aislado del mapa

```mermaid
flowchart TB
    ROOT["src/app/_layout.tsx (Fuentes + SafeArea + SessionProvider + ToastProvider)"]
    ROOT --> TABS["(tabs)/_layout.tsx (TopBar >= 1000px / BottomBar movil)"]
    ROOT --> DETAIL["tour/[id].tsx (Ficha, Gallery, RouteSection, Dates, Reviews, BookingPanel)"]

    TABS --> EXP["(tabs)/index.tsx (Explorar: globo a mapa)"]
    TABS --> RES["(tabs)/reservas.tsx (Proximas, hechas, canceladas)"]
    TABS --> PUB["(tabs)/publicar.tsx (3 pasos: Ruta, Descripcion, Precio y fotos)"]
    TABS --> ACC["(tabs)/cuenta.tsx (Login, registro, perfil y mis tours)"]

    EXP --> MAPVIEW["map/MapView.tsx (Controlador de mensajes)"]
    DETAIL --> MAPVIEW
    PUB --> MAPVIEW

    MAPVIEW --> WEBFRAME["MapFrame.web.tsx (iframe sandbox sin allow-same-origin)"]
    MAPVIEW --> NATFRAME["MapFrame.tsx (WebView con originWhitelist y hosts permitidos)"]
    WEBFRAME <-->|"postMessage JSON"| MAPPAGE["map/mapPage.ts + mapStyle.ts + skyScript.ts"]
    NATFRAME <-->|"injectJavaScript / postMessage JSON"| MAPPAGE

    EXP --> APIJS["api.ts + tourCache.ts + session.tsx"]
    DETAIL --> APIJS
    RES --> APIJS
    PUB --> APIJS
    ACC --> APIJS
```

**Por qué está hecho así:** la misma página de mapa (`mapPage.ts`) sirve en web, iOS y Android sin pagar SDKs comerciales ni duplicar la interfaz de pines. El `sandbox` sin `allow-same-origin` impide que cualquier fallo dentro del mapa lea la sesión.

**Qué ganas y qué pagas:**
- *Ganas:* funciona en Expo Go, un solo código de mapa para 3 plataformas y aislamiento de seguridad fuerte.
- *Pagas:* hoy pueden coexistir hasta 3 contextos WebGL si visitas Explorar, Publicar y una ficha; `mapPage.ts` vive dentro de un template literal sin ESLint real; y el tema claro/oscuro se lee una sola vez al abrir la app.

**Dónde mirar:** [`frontend/src/map/MapView.tsx`](../frontend/src/map/MapView.tsx), [`MapFrame.web.tsx`](../frontend/src/map/MapFrame.web.tsx), [`MapFrame.tsx`](../frontend/src/map/MapFrame.tsx), [`mapPage.ts`](../frontend/src/map/mapPage.ts).

---

## 5. Flujo de autenticación, rotación y detección de robo por familia

```mermaid
sequenceDiagram
    participant C as Cliente (Web o Movil)
    participant A as AuthController
    participant L as Login / Refresh Service
    participant R as RedisRefreshTokenStore
    participant DB as PostgreSQL (users)

    C->>A: POST /api/v1/auth/login (identifier, password)
    Note over C,A: Web envia cabecera X-Globalest-Client: web
    A->>L: login(identifier, password)
    L->>DB: Buscar por username o email
    L->>L: Argon2id matches (o dummyHash si no existe)
    L->>R: createAndStore(userId, nuevo familyId)
    R-->>L: hash SHA-256 en refresh:<h1 y family:<f> (TTL 7d)
    L-->>A: accessToken (JWT HS256, 15m) + refreshToken (T1)
    alt Web
        A-->>C: Set-Cookie globalest_refresh=T1 (HttpOnly, SameSite=Strict) + JSON solo accessToken
    else Movil
        A-->>C: JSON con accessToken + refreshToken (guarda en SecureStore)
    end

    Note over C,R: Renovacion normal (T1 -> T2)
    C->>A: POST /api/v1/auth/refresh (T1)
    A->>R: GETDEL refresh:hash(T1) -> userId|familyId
    R->>R: SET refresh:used:hash(T1) = familyId (TTL 7d)
    R->>R: SET refresh:hash(T2) y UPDATE family:<f> = hash(T2)
    A-->>C: Nuevo accessToken + T2

    Note over C,R: T1 repetido antes de 10 s: 401, pero la sesion sigue
    Note over C,R: Intento de robo / replay con T1 ya gastado, pasados 10 s
    C->>A: POST /api/v1/auth/refresh (T1 otra vez)
    A->>R: GETDEL refresh:hash(T1) -> vacio
    R->>R: GET refresh:used:hash(T1) -> encuentra familyId
    R->>R: GETDEL family:<f> -> borra refresh:hash(T2)
    A-->>C: 401 INVALID_REFRESH_TOKEN (toda la sesion cortada)
```

**Por qué está hecho así:** en el navegador un script malicioso no puede robar el *refresh token* porque vive en una cookie `HttpOnly`. Y si un atacante lo roba en móvil o en red, en cuanto uno de los dos reuse un token antiguo se revoca la familia entera. Hay un margen de 10 segundos: una repetición inmediata se rechaza sin cerrar la sesión, porque suele ser un accidente.

**Riesgos de la auditoría, ya resueltos:** gastar el token y marcarlo como usado van en un solo script Lua, así que no queda hueco entre los dos pasos. En producción, las sesiones tienen su propio Redis con `noeviction`, aparte del de las cachés. Y `LoginService` ya no abre una transacción mientras corre Argon2id.

**Límite conocido:** en local, o si `REDIS_CACHE_HOST` queda vacío, sesiones y cachés comparten Redis. El de `docker-compose.yml` usa `allkeys-lru`: si se llena, puede borrar una sesión.

**Dónde mirar:** [`AuthController.java`](../backend/src/main/java/com/sebas/globalest/user/infrastructure/adapter/in/web/AuthController.java), [`RedisRefreshTokenStore.java`](../backend/src/main/java/com/sebas/globalest/user/infrastructure/adapter/out/cache/RedisRefreshTokenStore.java), [`session.tsx`](../frontend/src/session.tsx).

---

## 6. Flujo de exploración geoespacial (del globo al barrio)

```mermaid
sequenceDiagram
    participant U as Usuario
    participant E as Explore (index.tsx)
    participant M as MapLibre (mapPage.ts)
    participant H as useMapTours.ts
    participant P as PlaceController + Redis
    participant N as Nominatim OSM
    participant T as TourController (/map)
    participant PG as PostGIS

    M-->>E: onMoved (level 0..3, box visible)
    E->>H: useMapTours(text, category, box)
    alt Lo ya descargado cubre "box" y llegaron todos (tours == total)
        H-->>E: Reutiliza pines locales (0 peticiones HTTP)
    else Falta zona o se dejo algun tour fuera
        H->>T: GET /api/v1/tours/map?minLat..maxLon&q&category
        alt Sin filtro q
            T->>PG: FIND_PINS_SQL (&& ST_MakeEnvelope + COUNT(*) OVER (), max 300)
            PG-->>T: Pines ligeros + total real
        else Con filtro q
            T->>PG: findWithinBoundingBox (hasta 200 tours completos)
            T->>T: Filtra en memoria Java (TourSearchFilter)
        end
        T-->>H: { total, tours[] }
        H-->>E: Actualiza pines y recuerda en tourCache
        E->>M: postMessage { type: "tours", tours }
    end

    U->>E: Escribe "Kioto" y pulsa Buscar
    E->>P: GET /api/v1/places?q=kioto
    P->>P: Busca en Redis (TTL 30d)
    alt No estaba en cache
        P->>P: Turno Redis (1 cada 1,1 s, espera max 5 s)
        P->>N: GET /search?q=kioto&format=jsonv2&limit=1
        N-->>P: Coordenadas + recuadro
    end
    P-->>E: Lugar { lat, lon, radiusMeters }
    E->>M: postMessage { type: "camera", points }
```

**Por qué está hecho así:** con pocos tours en la base de datos, el globo recibe `total === tours.length` la primera vez y no vuelve a molestar al servidor mientras navegas. Al crecer el catálogo, `widen()` pide un 25 % extra por cada lado para suavizar desplazamientos cortos.

**Matices importantes detectados:**
- Si buscas un texto con `q`, el backend filtra en memoria sobre máximo 200 candidatos (`MAX_FILTER_CANDIDATES`): con catálogos grandes puede ocultar tours reales y devolver un `total` inexacto.
- `/map` solo filtra `tours.location`, ignorando las paradas (`tour_stops`), al revés que `/bbox` y `/nearby`.

**Dónde mirar:** [`useMapTours.ts`](../frontend/src/map/useMapTours.ts), [`box.ts`](../frontend/src/map/box.ts), [`FindToursByRegionService.java`](../backend/src/main/java/com/sebas/globalest/tour/application/service/FindToursByRegionService.java), [`RedisPlaceSearchTurn.java`](../backend/src/main/java/com/sebas/globalest/place/infrastructure/adapter/out/cache/RedisPlaceSearchTurn.java).

---

## 7. Flujo de publicación (CDR de imágenes + zona horaria) y reserva anti-overbooking

```mermaid
sequenceDiagram
    participant U as Autor / Viajero
    participant FE as Publicar / BookingPanel
    participant MC as TourMediaController
    participant CDR as ImageSanitizer
    participant OC as ManageTourOccurrencesService
    participant BC as CreateBookingService
    participant PG as PostgreSQL

    Note over U,MC: 1. Subida segura de foto (CDR)
    U->>FE: Elige foto en PhotoPicker
    FE->>FE: photos.ts reduce y pasa a JPEG
    FE->>MC: POST /api/v1/media/tours (multipart, JWT)
    MC->>MC: Semaforo max 4 recodificaciones (timeout 2s)
    MC->>CDR: Verifica magic bytes + <= 12 MP antes de decodificar
    CDR->>CDR: Repinta solo pixeles en lienzo nuevo + mini 256px + media 1200px
    CDR-->>MC: Archivos limpios (sin EXIF/GPS ni payloads)
    MC-->>FE: 201 Created { url, width, height }

    Note over U,PG: 2. Publicacion de salida con zona horaria automatica
    U->>FE: Crea salida (fecha, hora, plazas)
    FE->>OC: POST /api/v1/tours/{id}/occurrences
    OC->>OC: Timeshape deduce ZoneId del punto de encuentro
    OC->>PG: INSERT tour_occurrences (con time_zone)

    Note over U,PG: 3. Reserva segura contra doble clic y sobreventa
    U->>FE: Pulsa "Reservar" (dos clics rapidos)
    FE->>BC: POST /api/v1/bookings + Idempotency-Key (UUID)
    BC->>PG: SELECT ... FROM tour_occurrences o JOIN tours t ... FOR UPDATE OF o
    Note over PG: Segunda transaccion espera aqui hasta que acabe la primera
    BC->>PG: Comprueba idempotency_key, no auto-reserva, no iniciada y plazas libres
    BC->>PG: INSERT bookings (indice unico parcial uk_bookings_user_idempotency)
    PG-->>BC: Commit y libera el bloqueo de esa salida
    BC-->>FE: 201 Created (o misma reserva si repite Idempotency-Key)
```

**Por qué está hecho así:**
- **CDR en imágenes:** en vez de intentar detectar virus en un archivo disfrazado de JPG, se extraen solo los píxeles y se crea una imagen nueva. Cualquier código oculto o metadato GPS desaparece.
- **`FOR UPDATE OF o` + `Idempotency-Key`:** el bloqueo cierra únicamente la fila de **esa salida concreta**, así dos viajeros pueden reservar salidas distintas del mismo tour a la vez sin pisarse, y un doble clic con la misma clave devuelve siempre una sola reserva.

**Mejoras prioritarias detectadas:**
- En `TourMediaController`, mover `file.getBytes()` **después** de adquirir el semáforo y limpiar fotos huérfanas que no acaben en ningún tour.
- En `ManageTourOccurrencesService`, sacar `timeZoneResolver.zoneAt(...)` **fuera** de `@Transactional` para no retener conexiones HikariCP si Timeshape se recarga.
- En `publicar.tsx`, ofrecer crear la primera salida en el mismo flujo (hoy el tour nace sin fechas reservables).

**Dónde mirar:** [`ImageSanitizer.java`](../backend/src/main/java/com/sebas/globalest/media/application/image/ImageSanitizer.java), [`TourMediaController.java`](../backend/src/main/java/com/sebas/globalest/tour/infrastructure/adapter/in/web/media/TourMediaController.java), [`ManageTourOccurrencesService.java`](../backend/src/main/java/com/sebas/globalest/tour/application/service/ManageTourOccurrencesService.java), [`BookingPostgresAdapter.java`](../backend/src/main/java/com/sebas/globalest/booking/infrastructure/adapter/out/persistence/BookingPostgresAdapter.java).

---

## 8. Reto para pensar

Imagina que publicas el backend en un VPS de 4 GB detrás de Nginx, y una noche se juntan dos cosas: un bot manda 100 intentos de login por minuto y un usuario sube 4 fotos PNG de 12 megapíxeles a la vez mientras `Timeshape` se ha soltado de la `SoftReference`.

**Pregunta:** ¿Qué recurso del sistema crees que se agota primero: la CPU, las 30 conexiones de HikariCP o la RAM de la JVM? *(Pista: sigue el hilo desde `LoginService.java:33` hasta `ManageTourOccurrencesService.java:48` y `TourMediaController.java:70`.)*
