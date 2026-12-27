import {
  clearTourCache,
  invalidateTour,
  onToursChange,
  recallFullTour,
  recallTour,
  rememberPins,
  rememberTours,
  toursChanged,
} from '../tourCache';

const TTL_MS = 5 * 60 * 1000;

beforeEach(clearTourCache);

afterEach(() => {
  jest.restoreAllMocks();
});

test('un pin del mapa no cuenta como ficha completa', () => {
  rememberPins([{ id: 'a', imageUrls: ['1'] }]);
  expect(recallTour('a')).toBeTruthy();
  expect(recallFullTour('a')).toBeNull();
  expect(recallFullTour('no-existe')).toBeNull();
});

test('rememberPins ignora entradas nulas o sin id sin lanzar', () => {
  expect(() => rememberPins([null, undefined, { name: 'sin id' }])).not.toThrow();
  expect(recallTour(undefined)).toBeNull();
  expect(recallTour(null)).toBeNull();
});

test('la ficha completa conserva todas las fotos aunque después llegue el pin', () => {
  rememberTours([{ id: 'a', imageUrls: ['1', '2'] }]);
  rememberPins([{ id: 'a', imageUrls: ['1'] }]);
  expect(recallFullTour('a').imageUrls).toEqual(['1', '2']);
});

test('al caducar los 5 minutos se borra la ficha y un pin puede sustituirla', () => {
  const now = jest.spyOn(Date, 'now').mockReturnValue(1000);
  rememberTours([{ id: 'a', imageUrls: ['1', '2'] }]);

  now.mockReturnValue(1000 + TTL_MS - 1);
  rememberPins([{ id: 'a', imageUrls: ['1'] }]);
  expect(recallFullTour('a').imageUrls).toEqual(['1', '2']);

  now.mockReturnValue(1000 + TTL_MS);
  expect(recallTour('a')).toBeNull();

  rememberTours([{ id: 'b', imageUrls: ['1', '2'] }]);
  now.mockReturnValue(1000 + TTL_MS * 2);
  rememberPins([{ id: 'b', imageUrls: ['pin'] }]);
  expect(recallTour('b').imageUrls).toEqual(['pin']);
  expect(recallFullTour('b')).toBeNull();
});

test('con tope LRU de 200, el 201 expulsa al primero salvo que se haya refrescado', () => {
  for (let i = 1; i <= 200; i += 1) rememberTours([{ id: `t-${i}` }]);
  rememberTours([{ id: 't-201' }]);
  expect(recallTour('t-1')).toBeNull();
  expect(recallTour('t-2')).toBeTruthy();
  expect(recallTour('t-201')).toBeTruthy();

  clearTourCache();
  for (let i = 1; i <= 200; i += 1) rememberTours([{ id: `t-${i}` }]);
  rememberTours([{ id: 't-1', refreshed: true }]);
  rememberTours([{ id: 't-201' }]);
  expect(recallTour('t-1').refreshed).toBe(true);
  expect(recallTour('t-2')).toBeNull();
  expect(recallTour('t-201')).toBeTruthy();
});

test('invalidateTour elimina la entrada guardada', () => {
  rememberTours([{ id: 'a' }]);
  invalidateTour('a');
  expect(recallTour('a')).toBeNull();
});

test('onToursChange avisa con toursChanged y deja de avisar al darse de baja', () => {
  const listener = jest.fn();
  const unsubscribe = onToursChange(listener);

  toursChanged();
  expect(listener).toHaveBeenCalledTimes(1);

  unsubscribe();
  toursChanged();
  expect(listener).toHaveBeenCalledTimes(1);
});
