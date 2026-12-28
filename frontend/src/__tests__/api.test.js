const answer = (status, body) => ({
  ok: status < 400,
  status,
  text: async () => (body === undefined ? '' : JSON.stringify(body)),
});

/**
 * Backend de mentira. "valid" es el único token de acceso que acepta; renovar entrega uno nuevo.
 */
function fakeBackend({ valid = 'nuevo', refresh = () => answer(200, { accessToken: 'nuevo', refreshToken: 'r2' }) } = {}) {
  const calls = [];
  global.fetch = jest.fn(async (url, { headers }) => {
    const path = url.replace(/^.*\/api\/v1/, '');
    calls.push([path, headers.Authorization ?? null]);
    if (path === '/auth/refresh') return refresh();
    if (headers.Authorization && headers.Authorization !== `Bearer ${valid}`) return answer(401, {});
    return answer(200, []);
  });
  return calls;
}

let api;
beforeEach(() => {
  jest.resetModules(); // cada prueba empieza sin sesión
  api = require('../api');
});

test('si el token ha caducado, se renueva y se repite la petición', async () => {
  const calls = fakeBackend();
  const onChange = jest.fn();
  api.listenTokens(onChange);
  api.setTokens({ accessToken: 'viejo', refreshToken: 'r1' });

  await api.getMyBookings();

  expect(calls).toEqual([
    ['/bookings/me', 'Bearer viejo'],
    ['/auth/refresh', null],
    ['/bookings/me', 'Bearer nuevo'],
  ]);
  expect(onChange).toHaveBeenCalledWith({ accessToken: 'nuevo', refreshToken: 'r2' });
});

test('varias peticiones caducadas a la vez renuevan una sola vez', async () => {
  const calls = fakeBackend();
  api.setTokens({ accessToken: 'viejo', refreshToken: 'r1' });
  await Promise.all([api.getMyBookings(), api.getMyTours(), api.getTourHistory()]);
  expect(calls.filter(([path]) => path === '/auth/refresh')).toHaveLength(1);
});

test('si la sesión ya no vale, una lectura GET sigue como invitado', async () => {
  const calls = fakeBackend({ refresh: () => answer(401, {}) });
  const onChange = jest.fn();
  api.listenTokens(onChange);
  api.setTokens({ accessToken: 'viejo', refreshToken: 'r1' });

  await api.getTourHistory();

  expect(onChange).toHaveBeenCalledWith(null);
  expect(calls.at(-1)).toEqual(['/tours/history', null]);
});

test('si la sesión ya no vale, una mutación POST no se repite como invitado', async () => {
  const calls = fakeBackend({ refresh: () => answer(401, {}) });
  const onChange = jest.fn();
  api.listenTokens(onChange);
  api.setTokens({ accessToken: 'viejo', refreshToken: 'r1' });

  await expect(api.createBooking({ occurrenceId: '1', seats: 1 }, 'idem-1')).rejects.toMatchObject({ status: 401 });

  expect(onChange).toHaveBeenCalledWith(null);
  expect(calls).toEqual([
    ['/bookings', 'Bearer viejo'],
    ['/auth/refresh', null],
  ]);
});

test('en la web el token de renovación va en la cookie: nunca se envía ni se guarda aquí', async () => {
  jest.resetModules();
  require('react-native').Platform.OS = 'web'; // antes de cargar api.ts, que lo mira al empezar
  api = require('../api');
  const requests = [];
  global.fetch = jest.fn(async (url, options) => {
    requests.push(options);
    return answer(200, { accessToken: 'nuevo', refreshToken: null });
  });

  await api.refreshTokens('marca');

  expect(requests[0].body).toBeUndefined();
  expect(requests[0].credentials).toBe('include');
  expect(requests[0].headers['X-Globalest-Client']).toBe('web');
});

test('un corte de conexión al renovar no cierra la sesión', async () => {
  fakeBackend({ refresh: () => { throw new TypeError('sin red'); } });
  const onChange = jest.fn();
  api.listenTokens(onChange);
  api.setTokens({ accessToken: 'viejo', refreshToken: 'r1' });

  await expect(api.getMyBookings()).rejects.toMatchObject({ code: 'NETWORK' });
  expect(onChange).not.toHaveBeenCalled();
});

test('los errores del backend llegan con su código, su texto y sus campos', async () => {
  global.fetch = jest.fn(async () =>
    answer(400, { detail: 'Datos incorrectos', errorCode: 'VALIDATION', violations: [{ field: 'email', message: 'mal' }] })
  );
  await expect(api.registerUser({})).rejects.toMatchObject({
    status: 400, code: 'VALIDATION', message: 'Datos incorrectos', violations: [{ field: 'email', message: 'mal' }],
  });
});

test('las fotos subidas apuntan al backend actual y las de fuera solo se permiten por https', () => {
  expect(api.imageUrl('http://10.0.2.2:8080/api/v1/media/tours/a.jpg')).toBe(`${api.API_URL}/api/v1/media/tours/a.jpg`);
  expect(api.imageUrl('https://otra.web/foto.jpg')).toBe('https://otra.web/foto.jpg');
  expect(api.imageUrl('javascript:alert(1)')).toBeNull();
  expect(api.imageUrl('data:image/svg+xml,<svg/>')).toBeNull();
  expect(api.imageUrl('http://inseguro.ejemplo/foto.jpg')).toBeNull();
  expect(api.imageUrl(undefined)).toBeUndefined();
});

test('las copias reducidas solo se piden de las fotos propias y de Unsplash', () => {
  expect(api.imageUrl('http://10.0.2.2:8080/api/v1/media/tours/a.jpg', 'mini')).toBe(`${api.API_URL}/api/v1/media/tours/a.jpg?size=mini`);
  expect(api.imageUrl('https://otra.web/foto.jpg', 'mini')).toBe('https://otra.web/foto.jpg');
  const demo = 'https://images.unsplash.com/photo-1?auto=format&fit=crop&w=900&q=80';
  expect(api.imageUrl(demo, 'mini')).toBe('https://images.unsplash.com/photo-1?auto=format&fit=crop&w=256&q=80');
  expect(api.imageUrl(demo, 'media')).toBe(demo);
});

test('el mapa pide su recuadro y no envía los filtros vacíos', async () => {
  const calls = fakeBackend();
  await api.getMapTours({ box: [40.3, -3.8, 40.5, -3.6], q: '', category: 'cultura' });
  expect(calls[0][0]).toBe('/tours/map?minLat=40.3&minLon=-3.8&maxLat=40.5&maxLon=-3.6&limit=300&category=cultura');
});

test('los identificadores en la ruta se codifican para evitar path traversal', async () => {
  const calls = fakeBackend();
  await api.getTour('../users/me');
  await api.getOccurrences('id/con?extra=1');
  await api.cancelBooking('abc/../def');
  expect(calls.map(([path]) => path)).toEqual([
    '/tours/..%2Fusers%2Fme',
    '/tours/id%2Fcon%3Fextra%3D1/occurrences',
    '/bookings/abc%2F..%2Fdef/cancel',
  ]);
});

test('findPlace devuelve null con PLACE_NOT_FOUND y relanza otros errores', async () => {
  global.fetch = jest.fn(async () => answer(404, { errorCode: 'PLACE_NOT_FOUND', detail: 'No existe' }));
  await expect(api.findPlace('Atlántida')).resolves.toBeNull();

  global.fetch = jest.fn(async () => answer(500, { errorCode: 'SERVICE_UNAVAILABLE', detail: 'Caído' }));
  await expect(api.findPlace('Madrid')).rejects.toMatchObject({ status: 500, code: 'SERVICE_UNAVAILABLE' });
});

test('si la petición supera el tiempo de espera, rechaza con código TIMEOUT', async () => {
  jest.useFakeTimers();
  try {
    global.fetch = jest.fn(
      (_url, { signal }) =>
        new Promise((_resolve, reject) => {
          signal.addEventListener('abort', () => {
            reject(Object.assign(new Error('Aborted'), { name: 'AbortError' }));
          });
        }),
    );

    const pending = api.getTour('t-lento');
    jest.advanceTimersByTime(15000);
    await expect(pending).rejects.toMatchObject({ code: 'TIMEOUT' });
  } finally {
    jest.useRealTimers();
  }
});

test('retirar un tour y cancelar una salida son POST, y el motivo solo viaja si lo hay', async () => {
  const sent = [];
  global.fetch = jest.fn(async (url, { method, body }) => {
    sent.push([method, url.replace(/^.*\/api\/v1/, ''), body === undefined ? null : JSON.parse(body)]);
    return answer(204);
  });

  await api.withdrawTour('t1');
  await api.withdrawTour('t1', { category: 'SAFETY' });
  await api.cancelOccurrence('t1', 'o/1', { category: 'OTHER', note: 'obras' });

  expect(sent).toEqual([
    ['POST', '/tours/t1/withdraw', null],
    ['POST', '/tours/t1/withdraw', { category: 'SAFETY' }],
    ['POST', '/tours/t1/occurrences/o%2F1/cancel', { category: 'OTHER', note: 'obras' }],
  ]);
});
