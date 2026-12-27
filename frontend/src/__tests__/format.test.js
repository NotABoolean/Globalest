import {
  dateParts, formatDistance, formatMinutes, formatPrice, parseNumber, plural, toClock, toIsoDate,
} from '../format';

test('los precios se escriben como en España', () => {
  expect(formatPrice(25)).toBe('25 €');
  expect(formatPrice(25.5)).toBe('25,50 €');
  expect(formatPrice('12.50')).toBe('12,50 €');
  expect(formatPrice(0)).toBe('Gratis');
});

test('el precio escrito admite coma y punto, y rechaza lo que no es un número', () => {
  expect(parseNumber('25,50')).toBe(25.5);
  expect(parseNumber(' 25.5 ')).toBe(25.5);
  expect(parseNumber('0')).toBe(0);
  for (const wrong of ['', 'abc', '-5', '1e9', '1,2,3', '25 €']) expect(parseNumber(wrong)).toBeNull();
});

test('las duraciones juntan horas y minutos sin escribir ceros', () => {
  expect(formatMinutes(45)).toBe('45 min');
  expect(formatMinutes(60)).toBe('1 h');
  expect(formatMinutes(150)).toBe('2 h 30 min');
  expect(formatMinutes(0)).toBe('1 min');
});

test('las distancias pasan a kilómetros a partir de 1000 metros', () => {
  expect(formatDistance(999)).toBe('999 m');
  expect(formatDistance(1800)).toBe('1,8 km');
  expect(formatDistance(24300)).toBe('24 km');
});

test('la fecha es la del calendario de aquí, aunque en UTC ya sea otro día', () => {
  expect(toIsoDate(new Date(2026, 11, 31, 23, 59))).toBe('2026-12-31');
  expect(toIsoDate(new Date(2027, 0, 1, 0, 1))).toBe('2027-01-01');
  expect(dateParts('2026-12-22')).toEqual({ weekday: 'mar', day: 22, month: 'dic' });
});

test('horas y plurales', () => {
  expect(toClock(0)).toBe('00:00');
  expect(toClock(630)).toBe('10:30');
  expect(plural(1, 'parada')).toBe('1 parada');
  expect(plural(2, 'opinión', 'opiniones')).toBe('2 opiniones');
});
