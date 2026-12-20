import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';

export const options = {
  stages: [
    { duration: '1m', target: 50 },
    { duration: '1m', target: 200 },
    { duration: '1m', target: 500 },
    { duration: '1m', target: 1000 },
    { duration: '1m', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.05'],
    http_req_duration: ['p(95)<1000'],
  },
};

export default function () {
  const res = http.get(
    `${BASE_URL}/api/v1/tours/bbox?minLat=40.35&minLon=-3.78&maxLat=40.48&maxLon=-3.62&limit=30`
  );
  check(res, {
    'status 200': (r) => r.status === 200,
  });

  sleep(0.2 + Math.random() * 0.5);
}
