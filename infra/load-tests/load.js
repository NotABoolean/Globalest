import http from 'k6/http';
import { check, sleep } from 'k6';

// Reparte el tráfico entre las llamadas que hace la app (frontend/src/api.ts). Cada iteración es una
// sola petición, así que "--iterations 10000" son 10.000 peticiones (más una inicial para elegir tour).

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const TEST_TOUR_ID = __ENV.TEST_TOUR_ID || '';
const TEST_EMAIL = __ENV.TEST_EMAIL || '';
const TEST_PASSWORD = __ENV.TEST_PASSWORD || '';

const MAP_URL = `${BASE_URL}/api/v1/tours/map?minLat=40.35&minLon=-3.78&maxLat=40.48&maxLon=-3.62&limit=300`;

// Con el limitador activo, un 429 es la respuesta correcta: que k6 no lo cuente como error.
const okOrRateLimited = http.expectedStatuses(200, 429);

export const options = {
  stages: [
    { duration: '30s', target: 30 },
    { duration: '2m', target: 100 },
    { duration: '30s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<300', 'p(99)<800'],
  },
};

// Se ejecuta una vez, antes de la carga: elige el tour cuya ficha se va a abrir.
export function setup() {
  if (TEST_TOUR_ID) return { tourId: TEST_TOUR_ID };

  const res = http.get(MAP_URL);
  if (res.status !== 200) {
    throw new Error(`El mapa respondió ${res.status}. ¿Está arrancado el backend en ${BASE_URL}?`);
  }
  const [tour] = res.json('tours');
  if (!tour) throw new Error('No hay tours en Madrid. Ejecuta antes: .\\dev.cmd seed');
  return { tourId: tour.id };
}

export default function ({ tourId }) {
  const roll = Math.random();
  const tourUrl = `${BASE_URL}/api/v1/tours/${encodeURIComponent(tourId)}`;

  if (roll < 0.55) {
    // Mover el mapa
    const res = http.get(MAP_URL);
    check(res, { 'map 200': (r) => r.status === 200 });
  } else if (roll < 0.65) {
    // Filtrar el mapa por texto: más caro, porque carga los tours enteros para comparar
    const res = http.get(`${MAP_URL}&q=tapas`);
    check(res, { 'map con texto 200': (r) => r.status === 200 });
  } else if (roll < 0.75) {
    // Abrir un tour: ficha, horarios y reseñas
    const res = http.get(tourUrl);
    check(res, { 'detail 200': (r) => r.status === 200 });
  } else if (roll < 0.85) {
    const res = http.get(`${tourUrl}/occurrences`);
    check(res, { 'occurrences 200': (r) => r.status === 200 });
  } else if (roll < 0.95) {
    const res = http.get(`${tourUrl}/reviews`);
    check(res, { 'reviews 200': (r) => r.status === 200 });
  } else if (TEST_EMAIL && TEST_PASSWORD && roll < 0.97) {
    // Login opcional (Argon2id)
    const res = http.post(
      `${BASE_URL}/api/v1/auth/login`,
      JSON.stringify({ identifier: TEST_EMAIL, password: TEST_PASSWORD }),
      { headers: { 'Content-Type': 'application/json' }, responseCallback: okOrRateLimited }
    );
    check(res, { 'login 200 or 429': (r) => r.status === 200 || r.status === 429 });
  } else {
    // Buscar un lugar. Siempre el mismo: queda en caché y no se carga Nominatim, que es un servicio ajeno
    const res = http.get(`${BASE_URL}/api/v1/places?q=Madrid`, { responseCallback: okOrRateLimited });
    check(res, { 'places 200 or 429': (r) => r.status === 200 || r.status === 429 });
  }

  sleep(0.5 + Math.random());
}
