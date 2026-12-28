import { canStillCancel, dayText, hoursText, isOtherZone, needsForceMajeure, upcoming } from '../tour/departures';

const at = (id, startsAt) => ({ id, startsAt });

test('las salidas ya empezadas desaparecen y el resto va por orden', () => {
  const now = Date.parse('2027-06-01T08:00:00Z');
  const list = [
    at('tarde', '2027-06-03T08:00:00Z'),
    at('empieza ahora', '2027-06-01T08:00:00Z'),
    at('pasada', '2027-05-30T08:00:00Z'),
    at('pronto', '2027-06-01T08:00:01Z'),
  ];
  expect(upcoming(list, now).map((d) => d.id)).toEqual(['pronto', 'tarde']);
  expect(list[0].id).toBe('tarde'); // la lista original no se toca
});

test('se puede cancelar justo 24 horas antes, pero no después', () => {
  const departure = at('a', '2027-06-02T08:00:00Z');
  expect(canStillCancel(departure, Date.parse('2027-06-01T08:00:00Z'))).toBe(true);
  expect(canStillCancel(departure, Date.parse('2027-06-01T08:00:01Z'))).toBe(false);
});

test('el autor necesita causa mayor a menos de 7 días, y solo si alguien ha reservado', () => {
  const booked = { startsAt: '2027-06-08T08:00:00Z', capacity: 10, availableSeats: 7 };
  const empty = { ...booked, availableSeats: 10 };
  expect(needsForceMajeure(booked, Date.parse('2027-06-01T08:00:00Z'))).toBe(false); // justo 168 horas
  expect(needsForceMajeure(booked, Date.parse('2027-06-01T08:00:01Z'))).toBe(true);
  expect(needsForceMajeure(empty, Date.parse('2027-06-07T08:00:00Z'))).toBe(false);
});

test('la fecha y las horas se escriben como las puso el autor', () => {
  const departure = { date: '2026-12-22', startTime: '10:00:00', endTime: '12:30:00' };
  expect(dayText(departure)).toBe('mar 22 dic');
  expect(hoursText(departure)).toBe('10:00 – 12:30');
});

test('isOtherZone detecta si la zona horaria del tour coincide con la local', () => {
  const local = Intl.DateTimeFormat().resolvedOptions().timeZone;
  const other = local === 'UTC' ? 'Pacific/Auckland' : 'UTC';
  expect(isOtherZone({ timeZone: local })).toBe(false);
  expect(isOtherZone({ timeZone: other })).toBe(true);
});
