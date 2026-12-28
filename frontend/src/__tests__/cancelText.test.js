import { lang, setLanguage } from '../i18n';
import { cancelText } from '../tour/cancelText';

const cancelled = (more) => ({ status: 'CANCELLED', tourRemoved: false, cancelReason: null, cancelCategory: null, ...more });

let before;
beforeEach(() => {
  before = lang;
  setLanguage('es');
});
afterEach(() => setLanguage(before));

test.each([
  ['la canceló quien viajaba', { cancelReason: 'TRAVELER_CANCELLED' }, 'La cancelaste tú.'],
  ['quitaron la salida', { cancelReason: 'DEPARTURE_CANCELLED' }, 'Quien lo organiza canceló esta salida.'],
  ['el tour ya no está', { cancelReason: 'TOUR_UNAVAILABLE', tourRemoved: true }, 'Este tour ya no está disponible.'],
  ['causa mayor', { cancelReason: 'FORCE_MAJEURE', cancelCategory: 'WEATHER', tourRemoved: true }, 'Se canceló por causa mayor. Motivo: Mal tiempo.'],
  ['«otro motivo» no se explica con «otro motivo»', { cancelReason: 'FORCE_MAJEURE', cancelCategory: 'OTHER' }, 'Se canceló por causa mayor.'],
  ['causa mayor que esta versión no conoce', { cancelReason: 'FORCE_MAJEURE', cancelCategory: 'HUELGA' }, 'Se canceló por causa mayor.'],
  ['motivo que esta versión no conoce', { cancelReason: 'ALGO_NUEVO' }, 'Esta salida se canceló.'],
  ['antigua, con el tour retirado', { tourRemoved: true }, 'Este tour ya no está disponible.'],
])('%s', (_, booking, text) => {
  expect(cancelText(cancelled(booking))).toBe(text);
});

test('no dice nada si no hay nada que explicar', () => {
  expect(cancelText({ status: 'CONFIRMED', tourRemoved: false })).toBeNull();
  expect(cancelText(cancelled({}))).toBeNull(); // antigua: no se sabe por qué
  expect(cancelText({ status: 'CONFIRMED', tourRemoved: true })).toBe('Este tour ya no está disponible.'); // ya hecha
});

test('el motivo sale en el idioma de quien lee', () => {
  setLanguage('en');
  expect(cancelText(cancelled({ cancelReason: 'FORCE_MAJEURE', cancelCategory: 'WEATHER' }))).toMatch(/Bad weather/);
});
