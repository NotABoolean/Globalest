import { createBookingAttempt } from '../tour/bookingAttempt';

test('repetir la misma reserva envía la misma clave', () => {
  const attempt = createBookingAttempt();
  const first = attempt.keyFor({ tourId: 'a', seats: 2 });
  expect(attempt.keyFor({ tourId: 'a', seats: 2 })).toBe(first);
});

test('cambiar las plazas o terminar el intento estrena clave', () => {
  const attempt = createBookingAttempt();
  const first = attempt.keyFor({ tourId: 'a', seats: 2 });
  const changed = attempt.keyFor({ tourId: 'a', seats: 3 });
  expect(changed).not.toBe(first);
  attempt.finish();
  expect(attempt.keyFor({ tourId: 'a', seats: 3 })).not.toBe(changed);
});
