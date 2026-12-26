import { clearTourCache, recallFullTour, recallTour, rememberPins, rememberTours } from '../tourCache';

beforeEach(clearTourCache);

test('un pin del mapa no cuenta como ficha completa', () => {
  rememberPins([{ id: 'a', imageUrls: ['1'] }]);
  expect(recallTour('a')).toBeTruthy();
  expect(recallFullTour('a')).toBeNull();
  expect(recallFullTour('no-existe')).toBeNull();
});

test('la ficha completa conserva todas las fotos aunque después llegue el pin', () => {
  rememberTours([{ id: 'a', imageUrls: ['1', '2'] }]);
  rememberPins([{ id: 'a', imageUrls: ['1'] }]);
  expect(recallFullTour('a').imageUrls).toEqual(['1', '2']);
});
