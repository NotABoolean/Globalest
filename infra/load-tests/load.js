import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const TEST_TOUR_ID = __ENV.TEST_TOUR_ID || '';
const TEST_EMAIL = __ENV.TEST_EMAIL || '';
const TEST_PASSWORD = __ENV.TEST_PASSWORD || '';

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

export default function () {
  const roll = Math.random();

  if (roll < 0.45) {
    // Lectura de mapa por recuadro (PostGIS GIST)
    const res = http.get(
      `${BASE_URL}/api/v1/tours/bbox?minLat=40.35&minLon=-3.78&maxLat=40.48&maxLon=-3.62&limit=30`
    );
    check(res, { 'bbox 200': (r) => r.status === 200 });
  } else if (roll < 0.70) {
    // Búsqueda por radio
    const res = http.get(
      `${BASE_URL}/api/v1/tours/nearby?lat=40.416775&lon=-3.703790&radiusMeters=5000&limit=20`
    );
    check(res, { 'nearby 200': (r) => r.status === 200 });
  } else if (roll < 0.85 && TEST_TOUR_ID) {
    // Ficha de un tour concreto
    const res = http.get(`${BASE_URL}/api/v1/tours/${encodeURIComponent(TEST_TOUR_ID)}`);
    check(res, { 'detail 200': (r) => r.status === 200 });
  } else if (roll < 0.90) {
    // Buscador de lugares (acepta 429 si el rate limit está activo en staging)
    const res = http.get(`${BASE_URL}/api/v1/places?q=Madrid`);
    check(res, {
      'places ok or rate-limited': (r) => r.status === 200 || r.status === 429,
    });
  } else if (TEST_EMAIL && TEST_PASSWORD) {
    // Login opcional (Argon2id) — acepta 429 cuando el rate limit está activo
    const res = http.post(
      `${BASE_URL}/api/v1/auth/login`,
      JSON.stringify({ identifier: TEST_EMAIL, password: TEST_PASSWORD }),
      { headers: { 'Content-Type': 'application/json' } }
    );
    check(res, {
      'login 200 or 429': (r) => r.status === 200 || r.status === 429,
    });
  } else {
    const res = http.get(`${BASE_URL}/api/v1/tours/search?q=tapas&limit=20`);
    check(res, { 'search 200': (r) => r.status === 200 });
  }

  sleep(0.5 + Math.random());
}
