import { setLanguage, lang } from '../i18n';
import { fetchWalkingRoute, formatLeg, totalLeg } from '../walkingRoute';

const originalFetch = global.fetch;
let previousLang;

beforeEach(() => {
  previousLang = lang;
  setLanguage('es');
});

afterEach(() => {
  global.fetch = originalFetch;
  setLanguage(previousLang);
});

const mockResponse = ({ ok = true, status = 200, body } = {}) => {
  global.fetch = jest.fn(async () => ({
    ok,
    status,
    json: async () => body,
  }));
};

test('pide lon,lat a OSRM, devuelve [lat, lon] y concatena los pasos de varios tramos', async () => {
  const signal = new AbortController().signal;
  mockResponse({
    body: {
      code: 'Ok',
      waypoints: [{ distance: 12 }, { distance: 25 }, { distance: 40 }],
      routes: [
        {
          legs: [
            {
              distance: 500,
              duration: 360,
              steps: [
                { geometry: { coordinates: [[-3.70, 40.41], [-3.71, 40.42]] } },
                { geometry: { coordinates: [[-3.72, 40.43]] } },
              ],
            },
            {
              distance: 700,
              duration: 540,
              steps: [
                { geometry: { coordinates: [[-3.72, 40.43], [-3.73, 40.44]] } },
              ],
            },
          ],
        },
      ],
    },
  });

  const legs = await fetchWalkingRoute(
    [[40.41, -3.70], [40.42, -3.71], [40.44, -3.73]],
    signal
  );

  expect(global.fetch).toHaveBeenCalledWith(
    'https://routing.openstreetmap.de/routed-foot/route/v1/foot/-3.7,40.41;-3.71,40.42;-3.73,40.44?overview=false&steps=true&geometries=geojson',
    { signal }
  );
  expect(legs).toEqual([
    { path: [[40.41, -3.70], [40.42, -3.71], [40.43, -3.72]], distance: 500, duration: 360 },
    { path: [[40.43, -3.72], [40.44, -3.73]], distance: 700, duration: 540 },
  ]);
});

test('acepta una parada a 1000 m de la calle y rechaza una a 1001 m', async () => {
  const okBody = (distance) => ({
    code: 'Ok',
    waypoints: [{ distance: 0 }, { distance }],
    routes: [{ legs: [{ distance: 120, duration: 90, steps: [{ geometry: { coordinates: [[1, 2]] } }] }] }],
  });

  mockResponse({ body: okBody(1000) });
  await expect(fetchWalkingRoute([[2, 1], [2.01, 1.01]])).resolves.toHaveLength(1);

  mockResponse({ body: okBody(1001) });
  await expect(fetchWalkingRoute([[2, 1], [2.01, 1.01]])).rejects.toThrow(
    'No hay un camino a pie entre estas paradas.'
  );
});

test('lanza un error de disponibilidad si OSRM responde con un estado HTTP de error', async () => {
  mockResponse({ ok: false, status: 503, body: {} });
  await expect(fetchWalkingRoute([[40.4, -3.7], [40.41, -3.71]])).rejects.toThrow(
    'El servicio de rutas no está disponible.'
  );
});

test('lanza un error de ruta si OSRM devuelve un código distinto de Ok', async () => {
  mockResponse({ body: { code: 'NoRoute', waypoints: [] } });
  await expect(fetchWalkingRoute([[40.4, -3.7], [40.41, -3.71]])).rejects.toThrow(
    'No hay un camino a pie entre estas paradas.'
  );
});

test('formatLeg escribe distancia y minutos de forma legible', () => {
  expect(formatLeg({ distance: 1800, duration: 1440 })).toBe('1,8 km · 24 min');
  expect(formatLeg({ distance: 850, duration: 3900 })).toBe('850 m · 1 h 5 min');
});

test('totalLeg suma varios tramos y devuelve ceros con una lista vacía', () => {
  expect(
    totalLeg([
      { distance: 500, duration: 360 },
      { distance: 1300, duration: 900 },
    ])
  ).toEqual({ distance: 1800, duration: 1260 });
  expect(totalLeg([])).toEqual({ distance: 0, duration: 0 });
});
