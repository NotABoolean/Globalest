import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';

export const options = {
  vus: 5,
  duration: '30s',
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<300'],
  },
};

export default function () {
  const health = http.get(`${BASE_URL}/actuator/health`);
  check(health, { 'health 200': (r) => r.status === 200 });

  // El mapa de la app
  const map = http.get(
    `${BASE_URL}/api/v1/tours/map?minLat=40.35&minLon=-3.78&maxLat=40.48&maxLon=-3.62&limit=300`
  );
  check(map, { 'map 200': (r) => r.status === 200 });

  // Rutas de la API que la app no usa hoy, pero que deben seguir respondiendo
  const bbox = http.get(
    `${BASE_URL}/api/v1/tours/bbox?minLat=40.35&minLon=-3.78&maxLat=40.48&maxLon=-3.62&limit=20`
  );
  check(bbox, { 'bbox 200': (r) => r.status === 200 });

  const nearby = http.get(
    `${BASE_URL}/api/v1/tours/nearby?lat=40.416775&lon=-3.703790&radiusMeters=5000&limit=20`
  );
  check(nearby, { 'nearby 200': (r) => r.status === 200 });

  sleep(1);
}
