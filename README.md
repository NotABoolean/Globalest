# Globalest

> Descubrir y reservar tours locales sobre un globo que se convierte en mapa de calles.

**Demo:** [globalest.pages.dev](https://globalest.pages.dev). Funciona sin servidor: los tours son inventados y lo que hagas se queda en tu navegador.

---

## Qué hace hoy

* **Explorar:** tours en el mapa, por zona o por texto, y búsqueda de lugares de todo el mundo.
* **Publicar:** tours con fotos, hasta 20 paradas y salidas con fecha, hora y plazas. Pueden hacerlo viajeros y empresas; solo las empresas los promocionan.
* **Reservar:** plazas en una salida concreta, sin vender de más. Se cancela hasta 24 horas antes.
* **Cancelar con garantías:** quien organiza cancela una salida o retira un tour hasta 7 días antes. Después, solo por causa mayor si hay reservas, y el viajero ve el motivo.
* **Opinar:** una opinión por persona y tour.
* **Cuenta:** perfil con foto, cinco idiomas (español, catalán, inglés, italiano y alemán) y borrado de la cuenta.

**Todavía no:** pagos, correos, chat, feed social ni verificación de empresas.

---

## Tecnología

* **Backend:** Java 25 + Spring Boot 4.1.4
* **Base de datos:** PostgreSQL + PostGIS, con migraciones de Flyway
* **Caché, sesiones y límites de peticiones:** Redis
* **Seguridad:** JWT y contraseñas con Argon2id
* **Web y móvil:** Expo (React Native y React Native Web) en TypeScript, con MapLibre para el mapa
* **Observabilidad:** Prometheus y Grafana
* **Documentación de la API:** OpenAPI / Swagger UI

---

## Arquitectura del backend

Hexagonal (*Ports & Adapters*) y organizada por funcionalidad. Cada módulo separa `domain` (Java puro), `application` e `infrastructure`. Un test de ArchUnit comprueba que se respeta.

```text
com.sebas.globalest/
├── booking/   Reservas y plazas
├── media/     Limpieza y guardado de fotos
├── place/     Búsqueda de lugares (Nominatim, con caché)
├── review/    Opiniones
├── tour/      Tours, paradas, salidas y búsqueda en el mapa
├── user/      Cuentas, sesiones y perfiles
└── shared/    Seguridad, errores y configuración común
```

Los diagramas y el detalle están en [docs/arquitectura-y-flujos.md](docs/arquitectura-y-flujos.md).

---

## Puesta en marcha en local

Hace falta Docker, Java 25 y Node 22.

### 1. Clonar y configurar

```bash
git clone https://github.com/NotABoolean/Globalest.git
cd Globalest
cp .env.example .env
```

Los valores de `.env.example` sirven solo para desarrollo.

### 2. Base de datos y Redis

```bash
docker compose up -d
```

### 3. Backend

```bash
cd backend
./mvnw spring-boot:run
```

La API queda en `http://localhost:8080` y Swagger UI en `http://localhost:8080/swagger-ui.html`.

### 4. Web

En otra terminal:

```bash
cd frontend
npm ci
npm run web
```

### Pruebas

```bash
cd backend && ./mvnw test     # necesita Docker
cd frontend && npm test
```

---

## Publicar

* **La demo o un servidor propio:** [docs/despliegue-web.md](docs/despliegue-web.md)
* **Cambios del proyecto:** [CHANGELOG.md](CHANGELOG.md)
